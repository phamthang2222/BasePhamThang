# AGENTS.md: rules for BasePhamThang

For AI agents and developers who work on this base or on an app made from it.

## Before you code

1. Read "What the base provides" at the end of this file before you add a class, screen, dialog, adapter or repository. It lists the packages, base classes, extensions and templates that the base already has.
2. Look at the nearest existing screen or repository in the app and follow it. If the app's code differs from this file, the app's code wins for names and packages.
3. If old code breaks a rule below, follow the rule in new code and report the old code. Do not refactor it unasked.

## Stack

- Kotlin only, XML with ViewBinding, no Compose. Single module `:app`, code package `com.phamthang.base`.
- Hilt, coroutines, `StateFlow`/`SharedFlow`, Room, Retrofit with Gson, Glide, Navigation, Lottie. Versions live in `gradle/libs.versions.toml`; add a dependency there, never inline.
- No `LiveData`, `RxJava` or `EventBus`.
- Callbacks that the ads SDK or the base requires are fine. Do not design your own APIs around callbacks.
- Read `namespace` and `applicationId` from Gradle and never change them unasked.

## Layers

| Layer | Holds | May import | Never imports |
| :--- | :--- | :--- | :--- |
| `domain/` | Models, repository interfaces, use cases | Kotlin, coroutines, `javax.inject` | Android, `core/`, `data/`, `presentation/` |
| `data/` | Repository implementations, Dto, Entity, Dao, Api, mappers, preferences | `domain/` | `core/`, `presentation/` |
| `core/` | What every app shares: ads, base classes, extensions, views, dialogs | `domain/`; only `core/di` imports `data/` | `presentation/` |
| `presentation/` | Activities, Fragments, adapters, ViewModels, UI states | `domain/`, `core/` | `data/` |

`ArchitectureTest` checks these rules. Never weaken it to make a change fit. When code in `core/` must open a screen, add a function to `AppNavigator` and implement it in `presentation/navigation/`.

## Screens and state

- No logic: extend `BaseBindingActivity<VB>` or `BaseBindingFragment<VB>`. Do not create an empty ViewModel.
- With logic: extend `BaseActivity<VM, VB>` or `BaseFragment<VM, VB>` with a `@HiltViewModel` that uses constructor injection.
- Annotate every new Activity with `@AndroidEntryPoint`: the base injects `appPreferences` and `appNavigator`, and crashes without it. Annotate a Fragment that uses a `@HiltViewModel` too.
- Expose one immutable state and keep the mutable one private, as in `HomeVM`:

```kotlin
private val _uiState = MutableStateFlow(FeatureUiState())
val uiState = _uiState.asStateFlow()
```

- Collect with `collectLifecycleFlow`. Launch in `viewModelScope`; run blocking I/O on `Dispatchers.IO`.
- Create a use case when there is a real rule to hold, as in `ShouldAskForRatingUseCase`, not to forward one repository call.
- **Back button:** the base ignores the system back button unless the layout has a view with the id `icBack`, or the Activity overrides `shouldAllowBackWithoutId()` to return `true`. Every new Activity needs one of the two. Put custom back behavior in `onBackPressCustom()`.
- Register each new Activity in `AndroidManifest.xml`.

## Data

- Interface and model in `domain/<feature>/`, the rest in `data/<feature>/`, bound with `@Binds` in `core/di/RepositoryModule.kt`. Copy the `wallpaper` sample.
- Wrap API and database calls in `resultOf { }`, which returns `Result<T>` and lets a cancelled coroutine stop. Observed Room data stays a `Flow`.
- A Dto or Entity never leaves `data/`. Make every field of a Dto nullable: Gson ignores Kotlin's null safety. End its name in `Dto`, so that ProGuard keeps it.
- Every write or one-time read in a Dao is a `suspend` function.
- Small settings go in `AppPreferences`. Never rename preference files, keys, tables or columns: installed apps use them.
- `DatabaseModule` uses `fallbackToDestructiveMigration()`: raising the database version without a `Migration` deletes user data. Write a migration, or ask first.

## Code rules

- No new `!!`. Use `?.`, `?:`, `let`, or `checkNotNull(value) { "reason" }`.
- No hardcoded user-facing text. Add strings to `values/strings.xml`. The base ships translations in `values-*`: say which new strings still need translating.
- Use `View.tap { }` or `clickWithBounce { }` instead of `setOnClickListener`: they block double clicks.
- Log with `logDebug` and `logError`.
- Keep functions short, with one responsibility. Follow the official Kotlin conventions.
- Release players, receivers and other held resources in the matching lifecycle callback.

## Tests

- JUnit4, MockK, Turbine, `kotlinx-coroutines-test`.
- Add or update a test when you change a ViewModel, use case or repository.
- Do not call statics or create dependencies inside a ViewModel, so that it stays testable.

## Finish

Run `./gradlew testDebugUnitTest assembleDebug`. Report what ran and its result; if it could not run, say so instead of claiming success.

## Other instruction files

- Ads, an ads Google Sheet, `AdsHelper`, `AdsKey`, `RemoteKeys`: you MUST read and follow `AGENT_ADS.md`.
- Layouts, drawables, colors or assets from Figma: you MUST read and follow `AGENT_FIGMA_UI.md`.

---

## What the base provides

### Packages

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

Where a new class goes:

| Class | Package |
| :--- | :--- |
| Model, repository interface, use case | `domain/<feature>/` |
| Repository implementation, Dto, Entity, Dao, Api, mapper | `data/<feature>/` |
| Activity, Fragment, ViewModel, UiState, adapter | `presentation/<feature>/` |
| View or dialog that several screens use | `core/ui/component/`, `core/ui/dialog/` |
| Extension | `core/extension/`, in the file of its receiver type |
| Hilt module | `core/di/`; navigation in `presentation/navigation/` |

Change `default_ui` only when the user asks. `wallpaper` is a sample: copy it for a new feature, delete it in an app that does not need it.

### Base classes

| Class | Override |
| :--- | :--- |
| `BaseBindingActivity<VB>` | `inflateBinding`, `initView`, optional `bindViewModel`. Offers `appPreferences`, `appNavigator`, `showActivity`, `showLoading`, `hideLoading`, `onBackPressCustom`, `onNetworkChanged`. Set `enableAppOpenResume = false` on a screen that must not show the resume ad |
| `BaseActivity<VM, VB>` | The same, plus `createViewModel` and a required `bindViewModel` |
| `BaseBindingFragment<VB>` | `inflateBinding(inflater, container)`, `initView`, optional `bindViewModel`. Offers `showActivity`, `activityViewModel()`, `baseActivity` |
| `BaseFragment<VM, VB>` | The same, plus `createViewModel` and a required `bindViewModel` |
| `BaseDialogFragment<VB>` | `getViewBinding(inflater, container)`, `initView`, `bindView`; optional `isDialogCancelable`. Show with `safeShow`, close with `dismissDialog` |
| `BaseBottomSheetFragment<VB>` | `setViewBinding(inflater, container)`, `initView`. Show with `safeShow`, close with `safeDismiss` |
| `BaseAdapter<VB, M>` | `areItemsTheSame`, `areContentsTheSame`, `onBindData`, optional `onItemClickListener`. Update with `submitList` |
| `BaseMultiTypeAdapter<M, VH>` | Lists with several view types, such as ads between items |
| `BasePopupWindow`, `BaseDialog` | Popups; older dialogs. Use `BaseDialogFragment` for new dialogs |

The base Activity already sets the locale, edge-to-edge and full screen, opens the no internet screen when the network drops, and turns on the resume ad.

### Extensions

Search `core/extension/` before you write a helper. Most used:

- View: `tap`, `tapWithVibrate`, `clickWithBounce`, `visible`, `gone`, `invisible`, `visibleOrGone`, `setEnableState`, `hideKeyboard`
- Image: `loadImage` (URL, resource, `Uri`, `Bitmap`)
- Flow: `collectLifecycleFlow`
- Context: `toast`, `hasPermission`, `openAppPermissionSettings`, `copyToClipboard`, `shareText`, `getLocalizedString`
- Others: `logDebug`, `logError`, `isTiRaMiSu()` and the other API level checks, time, file and number formats

### Templates

Activity with logic:

```kotlin
@AndroidEntryPoint
class DetailActivity : BaseActivity<DetailVM, ActivityDetailBinding>() {

    override fun createViewModel(): Class<DetailVM> = DetailVM::class.java

    override fun inflateBinding(): ActivityDetailBinding = ActivityDetailBinding.inflate(layoutInflater)

    override fun initView() {
        binding.btnSave.tap { viewModel.save() }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { render(it) }
    }
}
```

`activity_detail.xml` has a back button with the id `icBack`, so the base handles back.

Feature with data, as in `wallpaper`:

```text
domain/theme/  Theme.kt, ThemeRepository.kt
data/theme/    ThemeDto.kt, ThemeEntity.kt, ThemeMapper.kt, ThemeApi.kt, ThemeDao.kt, ThemeRepositoryImpl.kt
core/di/       bind ThemeRepositoryImpl in RepositoryModule, provide ThemeApi and ThemeDao
```

```kotlin
class ThemeRepositoryImpl @Inject constructor(
    private val api: ThemeApi,
    private val dao: ThemeDao
) : ThemeRepository {

    override fun observeAll(): Flow<List<Theme>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun refresh(): Result<Unit> = resultOf {
        dao.insertAll(api.getAll().mapNotNull { it.toEntity() })
    }
}
```
