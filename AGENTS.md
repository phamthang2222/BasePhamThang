# Android Development Agents - Rules & Skill Set

This document defines the rules and standards for AI Agents and developers working on the **BasePhamThang** project.

## 1. Core Architecture & Tech Stack
- **Architecture**: Strict MVVM (Model-View-ViewModel) + Clean Architecture.
- **Language**: Kotlin 100%. Follow idiomatic Kotlin (immutability, data classes, extension functions).
- **Dependency Injection**: Hilt (`@HiltViewModel`, `@Inject`, `@Module`, `@InstallIn`).
- **Asynchronous / Stream**: Kotlin Coroutines & StateFlow/SharedFlow. **DO NOT** use LiveData, RxJava, or Callbacks.
- **UI Framework**:  XML with ViewBinding if explicitly requested.

---

## 2. Package Structure & Dependency Rules

```text
com.phamthang.base
├── App.kt
├── core/               # Shared by every app; knows no screen
│   ├── ads/            # AdsHelper, NativeType
│   ├── base/           # BaseBindingActivity, BaseActivity, BaseBindingFragment, BaseFragment, dialogs, adapters
│   ├── di/             # DatabaseModule, NetworkModule, RepositoryModule
│   ├── extension/      # Kotlin/Android extensions, collectLifecycleFlow
│   ├── navigation/     # AppNavigator: how core/ opens a screen
│   ├── network/        # NetworkReceiver
│   ├── ui/             # component/, dialog/, rate/
│   └── util/           # Constants, SystemUtil, PermissionManager, AboutApp
├── domain/             # Pure Kotlin: models, repository interfaces, use cases
│   ├── preferences/    # AppPreferences
│   ├── rating/         # ShouldAskForRatingUseCase
│   └── wallpaper/      # Sample feature: Wallpaper, WallpaperRepository
├── data/               # Implementations of domain/: local/, wallpaper/ (Dto, Entity, Dao, Api, mapper)
└── presentation/
    ├── default_ui/     # splash, language, tutorial, permission, no_internet, setting, welcome_back, wellcome
    ├── home/           # HomeActivity, HomeVM, HomeUiState, home/, statistic/, settings/
    └── navigation/     # AppNavigatorImpl
```

- `presentation/` -> `domain/`, `core/`. **NEVER** `data/`.
- `data/` -> `domain/` only. **NEVER** `core/` or `presentation/`.
- `core/` -> `domain/`. Only `core/di` may import `data/`. **NEVER** `presentation/`: to open a screen, add a function to `AppNavigator`.
- `domain/` -> pure Kotlin, coroutines and `javax.inject`. **ZERO** Android imports.
- `ArchitectureTest` checks these rules. Never weaken it to make a change fit.
- `wallpaper` is the sample to copy for a new feature. Delete it in an app that does not need it.

---

## 3. Screens, ViewModels & State

- **Screens without logic**: extend `BaseBindingActivity<VB>` or `BaseBindingFragment<VB>`. **DO NOT** create an empty ViewModel.
- **Screens with logic**: extend `BaseActivity<VM, VB>` or `BaseFragment<VM, VB>` with a `@HiltViewModel` that gets its dependencies through the constructor.
- Every concrete Activity that extends these MUST have `@AndroidEntryPoint`: the base injects `appPreferences` and `appNavigator`.
- The base handles Back only when the layout has a view with the id `icBack`, or the Activity overrides `shouldAllowBackWithoutId()`.
- Expose UI State as a single `StateFlow<UiState>` (`.asStateFlow()`), keep `_uiState` private, and collect it with `collectLifecycleFlow`. `HomeVM` is the example.
- Launch in `viewModelScope`; use `Dispatchers.IO` for blocking work.
- Create a UseCase only when there is a real rule to hold, such as `ShouldAskForRatingUseCase`.

---

## 4. Data, Coding Standards & Testing

- Repositories are an `interface` in `domain/` and an `Impl` in `data/`, bound with `@Binds` in `core/di/RepositoryModule`.
- Return `Result<T>` from API and database calls with `resultOf { }`, which lets a cancelled coroutine stop.
- Never expose a Dto or Entity outside `data/`; map it to a domain model.
- Keep existing table names, columns, `SharedPreferences` files and keys: installed apps use them.
- No `!!`, no `LiveData`, no EventBus. Use `?.`, `?:`, `let` or `checkNotNull(...)`.
- Do not hardcode user-facing strings; use `@string/...`.
- Tests: JUnit4, `MockK`, `Turbine`, `kotlinx-coroutines-test`. Verify with `./gradlew testDebugUnitTest assembleDebug`.

---

## 5. Specialized Agent Skill Files
- **Ads Integration (`AGENT_ADS.md`)**: Whenever the task involves integrating ads, reading an Ads Google Sheet, updating `AdsKey` / `RemoteKeys`, or using `AdsHelper`, you MUST read and follow `AGENT_ADS.md`.
- **Figma to Android XML UI (`AGENT_FIGMA_UI.md`)**: Whenever the task involves building or updating Android XML layouts, drawables, colors, or assets from a Figma URL/design, you MUST read and follow `AGENT_FIGMA_UI.md`.
