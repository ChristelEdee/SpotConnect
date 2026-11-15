# The sign-in and sign-up screens

How the two auth screens are put together, where the state lives, and where to add the next field.
The routing that reaches them is described in [navigation.md](navigation.md).

## Why they are split

Each screen is three things that change for different reasons:

| Piece | File | Holds state? | Changes when |
|---|---|---|---|
| Entry point | `ui/login/LoginScreen.kt`, `ui/login/SignUpScreen.kt` | no, apart from the ViewModel it creates | a repository or navigation callback changes |
| Content | `ui/login/LogInContent.kt`, `ui/login/SignUpContent.kt` | no | the layout changes |
| Shared parts | `ui/login/AuthComponents.kt` | no | the look of both screens changes |
| State and work | `ui/viewmodels/LogInScreenViewModel.kt`, `ui/viewmodels/SignUpScreenViewModel.kt` | yes | Firebase calls, validation or error wording change |

```
Router
└── LogInScreen()                     stateful: builds the ViewModel, answers navigation
    └── LogInContent(state, …)        stateless: draws the form, reports taps
        └── AuthScaffold / AuthHeader / EmailField / PasswordField / AuthErrorText
            / AuthSubmitButton / AuthSwitchPrompt   shared with SignUpScreen
```

Each screen is therefore three files of its own — the entry point, the content and the ViewModel —
plus the components both screens share.

`LogInContent` and `SignUpContent` take a state object and callbacks only, so a `@Preview` needs no
Firebase, no ViewModel and no back stack — the previews at the bottom of each content file are
exactly that. The stateful entry points are the only place that knows where the ViewModel comes
from: they build it with a factory reading `LocalAppServices`, which is why neither screen casts the
`Application`.

## Shared components

The two screens are the same page in a different order, so the parts live in `AuthComponents.kt`
once:

- `AuthScaffold` — the gradient page and its padding.
- `AuthHeader` — "Welcome to SpotConnect!".
- `EmailField`, `PasswordField`, `UsernameField` — thin wrappers over one private `AuthTextField`
  that owns the border, size and colours. A new field is a wrapper, not a copy of the styling.
- `AuthErrorText` — the failure line, drawn only when there is a message.
- `AuthSubmitButton` — the main action, with the spinner state and the disabled rule passed in.
- `AuthSwitchPrompt` — "No account? Sign Up!" / "Already have an account? Log in!", where only the
  words differ.

Nothing in that file remembers anything: values come in, callbacks go out.

## Where the state lives

`LogInUiState` and `SignUpUiState` are the whole visible state of each form — the field text, the
error and the in-flight flag — plus a `canSubmit` rule so the button's disabled condition is stated
once instead of being rebuilt in the layout.

The ViewModels own the work:

- **`LogInViewModel.logIn`** signs in with Firebase Auth, then ensures the signed-in account has a
  profile (`ensureProfile`, which covers accounts created before profiles existed) before calling
  its `onSignedIn` callback. Failure lands in `error`; the form stays filled in.
- **`SignUpViewModel.signUp`** claims the username *before* the account exists — so a taken handle
  never leaves an account without a profile — then creates the Firebase user, sets the display name,
  and writes the profile. The four `ProfileResult` cases map to the four error messages on the form.

Credentials survive rotation because they live in the ViewModel, and deliberately do not survive a
process death: restoring a password to the screen without the user asking would be worse than
retyping it.

## Permissions

The runtime permission request is the one thing the ViewModel does not do, because it needs an
Activity to launch from. `SignUpViewModel` reports a created profile through `onProfileCreated`, and
`SignUpScreen` then asks via `rememberLauncherForActivityResult` — only on success, so a failed
sign-up never prompts. The result callback navigates whether the user granted or denied, matching
the app's rule that it works without those permissions.

## Adding a field to an auth screen

1. Add the property to the relevant UI state with a default.
2. Add a setter to the ViewModel that copies the state.
3. Draw it in the content function — reuse an existing wrapper in `AuthComponents.kt`, or add a thin
   one over `AuthTextField`.
4. Pass the setter through the stateful entry point.
5. If it gates the button, fold it into `canSubmit` rather than into the layout.

## Testing

The content functions are ordinary composables with no dependencies, and the ViewModels take
`FirebaseAuth` and `UserRepository` as constructor parameters, so a fake can be supplied without a
live Firebase project. The existing `ProfileViewModelTest` in `ui/profile/` shows the pattern used
in this project: a fake data source and a fake session.
