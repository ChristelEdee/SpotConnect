# Navigation and the shared layout

How the app moves between screens, what draws the bars around them, and where to add the next
screen. Routes live in `navigation/Route.kt`, the graph in `navigation/Router.kt`, the bars in
`layout/`, and the app-wide objects screens read are published from `provider/`.

## The layers

```
MainActivity
└── SpotConnectTheme
    └── AppProviders(services = SpotConnectApp)          // provider: LocalAppServices
        └── Router                                        // the only NavHost
            └── CompositionLocalProvider(LocalNavigator)  // provider: LocalNavigator
                └── Surface
                    └── MainLayout                         // hoisted above the NavHost
                        ├── AppTopBar                       // only for sections that have one
                        ├── AppBottomBar                    // only for sections that have one
                        └── NavHost
                            ├── LogInRoute
                            ├── SignUpRoute
                            ├── HomeRoute
                            ├── SocialRoute
                            ├── ProfileRoute
                            └── HistoryRoute
```

Two things about that picture:

- **`MainLayout` is above the `NavHost`, not inside it.** The bars compose once, so they do not
  animate every time a screen changes, and no screen can paint over them.
- **Both providers sit at that same level.** A screen navigates through `LocalNavigator.current` (or,
  more often, a callback the router passed in), and reads repositories through
  `LocalAppServices.current`. No composable downcasts `applicationContext` any more.

## Routes

A destination is a type, never a string. `navigation/Route.kt` is the only place a destination's
identity is written down, so a route that no longer exists is a compile error rather than a button
that opens nothing.

| Route | Screen | Section | Notes |
|---|---|---|---|
| `LogInRoute` | `LogInScreen` | `AUTH` | start destination of the app |
| `SignUpRoute` | `SignUpScreen` | `AUTH` | goes back to Log In |
| `HomeRoute` | `ui.home.HomeRoute()` → `HomeScreen` | `MAIN` | first tab; the entry point owns the ViewModel and step counter, so the graph imports it under an alias |
| `SocialRoute` | `SocialScreen` → `SocialContent` | `MAIN` | builds `SocialViewModel` from `LocalAppServices`; sample standings until friends' steps sync, see [social.md](social.md) |
| `HistoryRoute` | `HistoryScreen` | `MAIN` | builds its ViewModel from `LocalAppServices` |
| `ProfileRoute` | `ProfileScreen` | `MAIN` | shows `EditProfileScreen` in place while a draft is open |

Routes are `@Serializable`, because Navigation Compose turns the type into the route. The screens
above take no arguments, so they are `data object`s: one instance, nothing to encode in the back
stack. The first screen that needs an argument declares a `data class` instead:

```kotlin
@Serializable
data class EncounterDetailRoute(val encounterId: String) : Route

composable<EncounterDetailRoute> { entry ->
    EncounterDetailScreen(encounterId = entry.toRoute<EncounterDetailRoute>().encounterId)
}
```

Both sides use the same type, so a missing or mistyped argument fails to compile.

### Why every destination is a direct child of the `NavHost`

The course's nested-graph pattern would put Log In and Sign Up inside an `AuthGraph`. That crashes
on launch here, and the fix is not a workaround: `NavGraphBuilder.build` resolves the start
destination only among the root graph's direct children, so a start destination inside a nested
graph throws

```
java.lang.IllegalStateException: Cannot find startDestination com.example.spotconnect.navigation.LogInRoute from NavGraph.
```

The behaviour a nested auth graph would provide is instead in `Navigator.completeAuthentication`,
which pops through Log In inclusively. If a nested graph is wanted later for a screen that is *not*
the start destination, add it then — the rules below are what a graph would otherwise enforce.

## Navigation rules

They live in `Navigator`, so no screen has to repeat them:

| Action | What it does | Why |
|---|---|---|
| `navigate(route)` | goes to `route`, stack untouched | plain forward navigation |
| `back()` | pops one destination, returns false at the start | lets the caller decide what "nothing to go back to" means |
| `canGoBack()` | whether a destination sits underneath the current one | separates moving within the app from back leaving it |
| `completeAuthentication()` | opens `HomeRoute` with `popUpTo<LogInRoute> { inclusive = true }` | signing in removes both gate screens, so back cannot return to them |
| `selectTab(route)` | pops to `HomeRoute` with `saveState = true`, then restores the tab | tab state is kept, and the stack does not grow with every tab tap |
| `completeSignOut()` | opens `LogInRoute` with `popUpTo<HomeRoute> { inclusive = true }` | logging out drops the tabs and their saved state, so back cannot re-enter the previous account |

### Backing out of the app

Inside the tabs, back is ordinary navigation: History and the other tabs return to Home, and an
open profile editor cancels its draft. From Home there is nothing underneath, so back would close
the app and end the session with it — silently, until now.

`Router` intercepts exactly that press (`section == MAIN && !navigator.canGoBack()`) and shows
`LogOutPrompt` instead: back from here signs you out, so only a confirmed answer calls
`Firebase.auth.signOut()` and `Navigator.completeSignOut()`. Anything else leaves the user where
they were, and the sign-in gate cannot be reached by backing through the tabs at all — it is
popped when signing in, so the only route to it is an explicit sign-out.

The tab bar derives its highlighted item from the current destination (`AppBottomBar`), so the
selected tab can never disagree with the screen on top. The sign-out itself — `Firebase.auth.signOut()`
— is called in `Router` next to `ProfileRoute`, where the profile's Log out button is answered;
the navigator only does the stack work.

Profile builds its `ProfileViewModel` from `LocalAppServices`, so it reads the same repositories as
every other screen and needs no `Application` cast.

## What the window looks like

`RouteChrome.kt` is the single source of truth for the bars:

- `sectionFor(destination)` maps the current destination to a `ScreenSection` (`AUTH`, `MAIN`, or
  `null` before anything has resolved).
- `chromeFor(section)` says which bars that section gets.

`AUTH` gets no bars, because the sign-in screens paint their own gradient over the whole window;
`null` gets no bars either, because drawing them for one frame would flash them over the sign-in
screen. `RouteChromeTest` pins that down.

## Motion and swiping

Every screen change animates, and the three tabs can be swiped between (issue #73). Both live in
`navigation/ScreenMotion.kt` and `navigation/TabSwipe.kt`, and the `NavHost` in `Router.kt` uses
them for all four of its transitions.

- **Which way things move** comes from `motionBetween`. Screens sit in two rows: the sign-in screens
  (Log In, Sign Up, onboarding) and the tabs followed by the profile. Moving further along a row
  slides the new screen in from the right; moving back slides it in from the left; moving between
  rows (signing in or out) cross-fades. Going back is the same change in reverse, so returning from
  the profile slides the other way without a rule of its own.
- **Slides cover the full width**, so the old and new screens sit side by side and are never drawn
  on top of each other. Every change takes `SCREEN_MOTION_MILLIS` (250 ms). The bars sit above the
  `NavHost`, so they stay still while the screens move.
- **Swiping** is a gesture on the `NavHost` that is only on while a tab is showing. A sideways drag
  of 72 dp, or a quicker flick, calls `Navigator.swipeTab`, which selects the next or previous tab
  through `selectTab`, the same call the bar makes. The back stack is therefore identical whether a
  tab was tapped or swiped to, and back still returns to Home. A drag that starts vertically is left
  to the list or column underneath, so Home and History scroll as before.
- **"Remove animations"** in the phone's accessibility settings is respected by Compose itself:
  with the animator duration scale at 0 the changes are instant.

The tabs are a `NavHost` destination each, not pages of a `HorizontalPager`. A pager would follow
the finger, but it would turn the three routes into one, which changes the back stack, how each tab
keeps its state, and the encounter alert's jump to Home. Swiping through `selectTab` keeps all of
that as it was.

`ScreenMotionTest` covers the directions and where a swipe lands. On a device, `TabSwipeTest` checks
the gesture against a scrolling column, and `ScreenTransitionsTest` stops each change half-way to
check which way the screens are moving and that swiping leaves the same back stack as tapping.

## Adding a screen

1. **Route** — add a `@Serializable data object` (or `data class` with arguments) to
   `navigation/Route.kt`.
2. **Graph** — add a `composable<YourRoute> { YourScreen(...) }` in `navigation/Router.kt`, and
   convert the callbacks the screen takes (for example `onBackClick = { navigator.back() }`).
3. **Section** — add the route to `sectionFor` so the bars are right. A new tab also needs an entry
   in `AppBottomBar`'s item list and in the tab list in `ScreenMotion.kt`, in the same place, and
   Home must stay the first tab because `selectTab` pops to it. Any new screen needs a `ScreenKey`
   so it slides the right way; an unknown one cross-fades.
4. **Screen** — take callbacks, not a `NavController`; read data through `LocalAppServices` (or a
   `remember…State` helper that already does).
5. **Docs** — add the route to the table above.

## Screens and previews

Screens receive actions as parameters, so `@Preview`s keep working without a provider or a back
stack: the previews in `ui/home`, `ui/history` and `ui/login` compose the stateless bodies
(`HomeContent`, `HistoryContent`, the parameterised `LogInScreen` overload). A composable that reads
`LocalAppServices` or `LocalNavigator` outside a provider throws on purpose — that is a wiring bug,
not a state the app can be in.
