const fs = require('fs');
const path = require('path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, serverTimestamp, query, where, orderBy } = require('firebase/firestore');

const RULES = fs.readFileSync(path.resolve(__dirname, '..', 'firestore.rules'), 'utf8');

const ALICE = 'alice';
const BOB = 'bob';

let testEnv;

beforeAll(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'spotconnect-rules-test',
    firestore: { rules: RULES },
  });
});

afterAll(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

const asUser = (uid) => testEnv.authenticatedContext(uid).firestore();
const asGuest = () => testEnv.unauthenticatedContext().firestore();

async function seedProfile(uid, username) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), 'users', uid), {
      username,
      displayName: username,
      visible: true,
      dailyStepGoal: 10000,
    });
  });
}

describe('profiles', () => {
  test('a user can write their own profile', async () => {
    await assertSucceeds(
      setDoc(doc(asUser(ALICE), 'users', ALICE), {
        username: 'alice',
        displayName: 'Alice',
        visible: true,
        dailyStepGoal: 10000,
      }),
    );
  });

  test('a user cannot write another profile', async () => {
    await assertFails(
      setDoc(doc(asUser(ALICE), 'users', BOB), {
        username: 'bob',
        displayName: 'Bob',
        visible: true,
        dailyStepGoal: 10000,
      }),
    );
  });

  test('a signed-in user can read another profile one at a time', async () => {
    await seedProfile(BOB, 'bob');
    await assertSucceeds(getDoc(doc(asUser(ALICE), 'users', BOB)));
  });

  test('nobody can list every profile', async () => {
    await seedProfile(BOB, 'bob');
    await assertFails(getDocs(collection(asUser(ALICE), 'users')));
  });

  test('a signed-out user cannot read a profile', async () => {
    await seedProfile(BOB, 'bob');
    await assertFails(getDoc(doc(asGuest(), 'users', BOB)));
  });
});

describe('encounters', () => {
  const encounter = (ownerId) => ({
    ownerId,
    otherUserId: BOB,
    time: 1700000000000,
  });

  test('a user can record their own encounter', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'users', ALICE, 'encounters', '1'), encounter(ALICE)));
  });

  test('a user cannot record an encounter for someone else', async () => {
    await assertFails(setDoc(doc(asUser(ALICE), 'users', BOB, 'encounters', '1'), encounter(BOB)));
  });

  test('a user cannot read another user\'s encounters', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'users', BOB, 'encounters', '1'), encounter(BOB));
    });
    await assertFails(getDoc(doc(asUser(ALICE), 'users', BOB, 'encounters', '1')));
  });

  // Deleting an encounter only removes it from the user's own history (section A.2).
  test('a user can delete their own copy of an encounter', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'users', ALICE, 'encounters', '1'), encounter(ALICE));
    });
    await assertSucceeds(deleteDoc(doc(asUser(ALICE), 'users', ALICE, 'encounters', '1')));
  });

  test('a user cannot delete the other person\'s copy', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'users', BOB, 'encounters', '1'), encounter(BOB));
    });
    await assertFails(deleteDoc(doc(asUser(ALICE), 'users', BOB, 'encounters', '1')));
  });
});

describe('daily activity', () => {
  const day = { userId: ALICE, date: '2026-11-25', steps: 8150, activeMinutes: 40, peopleMet: 3 };

  test('a user can save their own day', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'users', ALICE, 'dailyActivity', '2026-11-25'), day));
  });

  test('nobody else can read or write it', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'users', ALICE, 'dailyActivity', '2026-11-25'), day);
    });
    await assertFails(getDoc(doc(asUser(BOB), 'users', ALICE, 'dailyActivity', '2026-11-25')));
    await assertFails(setDoc(doc(asUser(BOB), 'users', ALICE, 'dailyActivity', '2026-11-25'), day));
  });
});

describe('friendships', () => {
  const request = { requesterId: ALICE, receiverId: BOB, status: 'PENDING', createdAt: 1700000000000 };

  test('two users can send, list, and cancel a pending request', async () => {
    const sender = asUser(ALICE);
    const receiver = asUser(BOB);
    const id = `${ALICE}_${BOB}`;
    await assertSucceeds(setDoc(doc(sender, 'friendships', id), request));
    const incoming = query(collection(receiver, 'friendships'), where('receiverId', '==', BOB),
      where('status', '==', 'PENDING'), orderBy('createdAt', 'desc'));
    const outgoing = query(collection(sender, 'friendships'), where('requesterId', '==', ALICE),
      where('status', '==', 'PENDING'), orderBy('createdAt', 'desc'));
    expect((await assertSucceeds(getDocs(incoming))).size).toBe(1);
    expect((await assertSucceeds(getDocs(outgoing))).size).toBe(1);
    await assertSucceeds(deleteDoc(doc(sender, 'friendships', id)));
    expect((await assertSucceeds(getDocs(incoming))).size).toBe(0);
  });

  test('the receiver can accept using the full-document write used by the sync queue', async () => {
    const id = `${ALICE}_${BOB}`;
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'friendships', id), request));
    await assertSucceeds(setDoc(doc(asUser(BOB), 'friendships', id), {
      ...request, status: 'ACCEPTED', updatedAt: serverTimestamp(),
    }));
    const saved = await assertSucceeds(getDoc(doc(asUser(ALICE), 'friendships', id)));
    expect(saved.data().status).toBe('ACCEPTED');
  });

  test('the requester can create a pending request', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'friendships', `${ALICE}_${BOB}`), request));
  });

  test('a stranger cannot create a request that names someone else as the requester', async () => {
    await assertFails(setDoc(doc(asUser(BOB), 'friendships', `${ALICE}_${BOB}`), request));
  });

  test('the receiver can accept the request', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), request);
    });
    await assertSucceeds(
      updateDoc(doc(asUser(BOB), 'friendships', `${ALICE}_${BOB}`), { status: 'ACCEPTED' }),
    );
  });

  test('the requester cannot accept their own request', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), request);
    });
    await assertFails(
      updateDoc(doc(asUser(ALICE), 'friendships', `${ALICE}_${BOB}`), { status: 'ACCEPTED' }),
    );
  });

  test('a request cannot be created as already accepted', async () => {
    await assertFails(
      setDoc(doc(asUser(ALICE), 'friendships', `${ALICE}_${BOB}`), { ...request, status: 'ACCEPTED' }),
    );
  });

  test('a user cannot send a request to themselves', async () => {
    await assertFails(
      setDoc(doc(asUser(ALICE), 'friendships', `${ALICE}_${ALICE}`), { ...request, receiverId: ALICE }),
    );
  });

  test('the receiver can decline the request', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), request);
    });
    await assertSucceeds(
      updateDoc(doc(asUser(BOB), 'friendships', `${ALICE}_${BOB}`), { status: 'DECLINED' }),
    );
  });

  test('either friend can end the friendship', async () => {
    const friends = { ...request, status: 'ACCEPTED' };
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), friends);
      await setDoc(doc(context.firestore(), 'friendships', `${BOB}_carol`), { ...friends, requesterId: BOB, receiverId: 'carol' });
    });
    await assertSucceeds(deleteDoc(doc(asUser(BOB), 'friendships', `${ALICE}_${BOB}`)));
    await assertSucceeds(deleteDoc(doc(asUser(BOB), 'friendships', `${BOB}_carol`)));
  });

  test('someone outside the friendship cannot end it', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), request);
    });
    await assertFails(deleteDoc(doc(asUser('carol'), 'friendships', `${ALICE}_${BOB}`)));
  });

  test('someone outside the friendship cannot read it', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'friendships', `${ALICE}_${BOB}`), request);
    });
    await assertFails(getDoc(doc(asUser('carol'), 'friendships', `${ALICE}_${BOB}`)));
  });
});

describe('blocks', () => {
  const block = { blockerId: ALICE, blockedId: BOB, createdAt: 1700000000000 };

  test('a user can block someone else', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'blocks', `${ALICE}_${BOB}`), block));
  });

  test('a user cannot block themselves', async () => {
    await assertFails(
      setDoc(doc(asUser(ALICE), 'blocks', `${ALICE}_${ALICE}`), { ...block, blockedId: ALICE }),
    );
  });

  test('the blocked user cannot remove the block', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'blocks', `${ALICE}_${BOB}`), block);
    });
    await assertFails(deleteDoc(doc(asUser(BOB), 'blocks', `${ALICE}_${BOB}`)));
  });

  test('the blocker can remove the block', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'blocks', `${ALICE}_${BOB}`), block);
    });
    await assertSucceeds(deleteDoc(doc(asUser(ALICE), 'blocks', `${ALICE}_${BOB}`)));
  });
});

describe('reports', () => {
  const report = { reporterId: ALICE, reportedId: BOB, reason: 'HARASSMENT', createdAt: 1700000000000 };

  async function seedReport() {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'reports', 'r1'), report);
    });
  }

  test('a user can report someone else', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'reports', 'r1'), report));
  });

  // Exactly what ReportRemoteSource writes, including the updatedAt the server fills in.
  test('the report the app writes is accepted, server timestamp included', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'reports', 'r1'), { ...report, updatedAt: serverTimestamp() }));
  });

  test('a user cannot file a report in someone else\'s name', async () => {
    await assertFails(setDoc(doc(asUser(ALICE), 'reports', 'r1'), { ...report, reporterId: BOB, reportedId: ALICE }));
  });

  test('a user cannot report themselves', async () => {
    await assertFails(setDoc(doc(asUser(ALICE), 'reports', 'r1'), { ...report, reportedId: ALICE }));
  });

  test('a report needs a reason the app knows', async () => {
    await assertFails(setDoc(doc(asUser(ALICE), 'reports', 'r1'), { ...report, reason: 'BORING' }));
  });

  test('a report cannot carry extra fields', async () => {
    await assertFails(setDoc(doc(asUser(ALICE), 'reports', 'r1'), { ...report, note: 'free text' }));
  });

  test('a signed-out user cannot report', async () => {
    await assertFails(setDoc(doc(asGuest(), 'reports', 'r1'), report));
  });

  test('nobody can read a report, not even the reporter or the reported user', async () => {
    await seedReport();
    await assertFails(getDoc(doc(asUser(ALICE), 'reports', 'r1')));
    await assertFails(getDoc(doc(asUser(BOB), 'reports', 'r1')));
  });

  test('a report cannot be changed or withdrawn', async () => {
    await seedReport();
    await assertFails(updateDoc(doc(asUser(ALICE), 'reports', 'r1'), { reason: 'SPAM' }));
    await assertFails(deleteDoc(doc(asUser(ALICE), 'reports', 'r1')));
  });
});

describe('bluetooth tokens', () => {
  const token = { userId: ALICE, validDate: 1700000000000 };

  test('a signed-in user can resolve someone else\'s token', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'tokens', 'token-a'), token);
    });
    await assertSucceeds(getDoc(doc(asUser(BOB), 'tokens', 'token-a')));
  });

  test('a user cannot register a token for someone else', async () => {
    await assertFails(setDoc(doc(asUser(BOB), 'tokens', 'token-b'), token));
  });

  test('a user cannot overwrite another user\'s token', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'tokens', 'token-a'), token);
    });
    await assertFails(setDoc(doc(asUser(BOB), 'tokens', 'token-a'), { ...token, userId: BOB }));
  });
});

describe('username claims', () => {
  test('a user can claim a free username for themselves', async () => {
    await assertSucceeds(setDoc(doc(asUser(ALICE), 'usernames', 'baby'), { uid: ALICE }));
  });

  test('a second user cannot claim a username that already exists', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'usernames', 'baby'), { uid: ALICE });
    });
    // setDoc on an existing document is an update, which the rules never allow.
    await assertFails(setDoc(doc(asUser(BOB), 'usernames', 'baby'), { uid: BOB }));
  });

  test('a user cannot claim a username for someone else', async () => {
    await assertFails(setDoc(doc(asUser(BOB), 'usernames', 'taken'), { uid: ALICE }));
  });

  test('a user can release their own claim', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'usernames', 'freed'), { uid: ALICE });
    });
    await assertSucceeds(deleteDoc(doc(asUser(ALICE), 'usernames', 'freed')));
  });

  test('someone else cannot release a claim', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'usernames', 'held'), { uid: ALICE });
    });
    await assertFails(deleteDoc(doc(asUser(BOB), 'usernames', 'held')));
  });

  test('a claim cannot be rewritten', async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), 'usernames', 'baby'), { uid: ALICE });
    });
    await assertFails(updateDoc(doc(asUser(ALICE), 'usernames', 'baby'), { uid: BOB }));
  });
});
