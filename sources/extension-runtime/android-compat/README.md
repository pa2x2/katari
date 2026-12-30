# Android stand-ins for the desktop extension host

Extensions are Android code. On desktop they run against the classes in this module, on top of a stub of the
Android SDK's `android.jar` that the build makes from the installed SDK (`AndroidStubJarTask`; it is not committed).
Classes this module defines are taken out of the stub, so the stub covers only what nothing here implements, and
each of its methods throws `"Stub!"`.

Only the desktop host uses this module. Nothing on Android depends on it.

## Where the code comes from

Most of `src/main/java` is copied from Suwayomi-Server at commit `6b481e8` (2026-10-21), directory
`AndroidCompat/src/main/java`, with every file's header and package kept. Their licences are in `LICENSE`:

- Files with an Android Open Source Project or Andy Bao header are under the Apache License 2.0.
- Files with a Suwayomi header, and files with no header, are under the Mozilla Public License 2.0, Suwayomi's
  licence. Two headerless exceptions: `android/os/shadows/` is derived from Robolectric (MIT), and
  `kotlinx/coroutines/android/HandlerDispatcher.kt` from kotlinx.coroutines (Apache License 2.0).

### Copied

| Tree | Files |
|---|---|
| `android/**` (annotation, app, arch, content, database incl. `sqlite`, graphics, net, os, preference, support, text, util, view, widget, and `webkit`'s `URLUtil` and `MimeTypeMap`) | 232 |
| `androidx/core` | 1 |
| `com/android/internal` | 5 |
| `dalvik` | 3 |
| `io/requery` | 1 |
| `kotlinx/coroutines/android` | 1 |
| `libcore` | 3 |
| `org/json` | 7 |
| `rx/android/schedulers` (Suwayomi keeps it in a directory named `rx.android.schedulers`) | 1 |
| `xyz/nulldev/androidcompat`: `replace/`, `res/BuildConfigCompat`, `info/`, `io/AndroidFiles`, `util/SafePath`, `util/UriExtensions`, and what the copied Android classes call: `androidimpl/` (the context and package manager), `db/ScrollableResultSet`, `service/ServiceSupport` | 13 |

`android/database/sqlite` is copied without a JDBC driver; none is added until an extension needs a database.

### Held back

- `app/cash/quickjs/**` and `com/squareup/duktape/**`, which run on GraalJS. Katari's own QuickJS bridge in
  `source-compat` is the only `QuickJs`, and Android has no Duktape.
- The rest of `android/webkit/**`, `org/chromium/**`, `xyz/nulldev/androidcompat/webkit/**` and `CallableArgument`,
  Suwayomi's web view on KCEF. `URLUtil` and `MimeTypeMap` are copied: they only read strings, and extensions call them
  without a web view. `CookieManager` and the web view are Katari's (below).
- Suwayomi's server glue: `AndroidCompat`, `AndroidCompatModule`, `AndroidCompatInitializer`, `util/KoinGlobalHelper`,
  `pm/` (`PackageController`, `InstalledPackage`, `PackageUtil`), `config/` and `io/sharedprefs/`. Katari's host
  replaces them.
- The Noto fonts in Suwayomi's resources. `Typeface` uses the system's fonts.

### Replaced

- Suwayomi's nine minimal `androidx.preference` classes. `src/main/java/androidx/preference` holds Katari's model of
  AndroidX Preference 1.2.1 instead (Apache License 2.0): `Preference`, `PreferenceGroup`, `PreferenceScreen`,
  `PreferenceCategory`, `PreferenceManager`, `PreferenceDataStore`, `TwoStatePreference`, `SwitchPreferenceCompat`,
  `CheckBoxPreference`, `DialogPreference`, `ListPreference`, `MultiSelectListPreference`, `EditTextPreference` and
  `SeekBarPreference`. They keep AndroidX's keys, titles, summaries and summary providers, values, entries,
  listeners, dependencies, attach and detach, and persistence through `SharedPreferences` or a
  `PreferenceDataStore`. They have no views, XML inflation, styled attributes or saved instance state.
- Suwayomi's `android/widget/EditText`, which only threw. `android/widget/TextView` and `EditText` hold Katari's model
  of AOSP's (Apache License 2.0): the text, hint, input type with its single-line rule and hiding of passwords, IME
  options, lines, horizontal scrolling, error, watchers and selection of an editor. A source's text setting
  configures one, so the settings host runs the source's bind listener and reads the result, and a dialog's is typed
  into in the app's own field. They have no drawing, resources, spans or input handling, and take no room in their
  layout.

### Added

Katari's models of classes Suwayomi leaves to the stub, each derived from AOSP's or AndroidX's (Apache License 2.0)
and limited to what extensions use:

- `android/content/res/Resources` and `Configuration`, and `android/util/DisplayMetrics`: the configuration and
  display metrics a context's and the system's resources report. The UI mode is normal and light or dark as the
  desktop prefers (`AndroidCompatEnvironment.isNightMode`), the density AOSP's default and the screen the size of a
  web page's window (`ExtensionPageWindow`). There are no resource tables: Android's own *OK* and *Cancel* are the
  app's, every other lookup by id throws `NotFoundException`, and themes resolve no styles.
- `android/text/SpannableString` and `SpannableStringInternal`, `android/text/style/CharacterStyle`,
  `MetricAffectingSpan`, `ClickableSpan` and `URLSpan`, `android/text/util/Linkify` and `android/util/Patterns`: text
  with spans, and the links in it. `Linkify` finds web and email addresses and an extension's own patterns; phone
  numbers, map addresses and its `TextView` overloads throw as the stub does.
- `android/widget/FrameLayout`, without a foreground, and `android/view/Gravity`: views laid out inside another.
- `android/graphics/Rect`, `RectF`, `Point` and `PointF`.
- `android/graphics/drawable/Drawable` and `ColorDrawable`: a drawable's bounds, alpha, state and callback, and a colour
  to give a window as its background.
- `android/graphics/Matrix` and `Path`, over Java's: a matrix scales and moves but has no perspective.
- `app.katari.extension.compat.graphics.PaintText`: how text looks in a `Paint`, by which `Paint` measures,
  `StaticLayout` breaks lines and `Canvas` draws, so they agree. Java's text layout sets it in the paint's typeface
  and, for characters that lacks, the system's fonts; lines break by ICU's rules, as on Android. A tab is as wide as a
  space.
- `android/graphics/pdf/PdfRenderer`, over the app's own PDF reader (`core/pdf`), and `android/os/ParcelFileDescriptor`: a
  page is drawn onto the whole of a bitmap and as for a screen; a clip, a transform or the print mode throws. A
  descriptor is a real one of a file on disk.
- `android/graphics/ColorMatrix`, `ColorFilter` and `ColorMatrixColorFilter`, the only filter `Canvas` applies.
- `app.katari.extension.compat.image`: ImageIO plugins over the app's own image code, through which `BitmapFactory`
  reads AVIF, HEIF and JPEG XL and `Bitmap.compress` writes WebP. An image larger than WebP holds is written as PNG,
  where Android's `compress` returns false.
- `androidx/core/content/ContextCompat`, which Katari's Android app ships, so extensions call it without bundling it:
  `getMainExecutor`.
- `me/zhanghai/android/libarchive`'s `Archive` and `ArchiveEntry`, which Katari's Android app ships too, over the
  desktop app's libarchive (`core/archive`): unpacking an archive from a file, its names read in the desktop's
  encoding, which is UTF-8 nearly everywhere.
- `android/webkit/CookieManager`: AOSP's class with an implementation after Android's WebView one, over the app's own
  cookie store, which the host provides as `app.katari.extension.compat.WebViewCookies`; so the cookies an extension sets are
  the ones the app's HTTP clients and web view send. URLs are normalised by `WebAddress`, an unparsable URL or cookie
  and a `Secure` cookie for a URL that isn't HTTPS are ignored, and callbacks run on the calling thread's `Looper`,
  which a call with a callback needs. AOSP's hidden `getCookie` and `hasCookies` overloads are left out. File scheme
  cookies are never kept.
- `android/webkit/WebView`, `WebSettings`, `WebViewClient`, `WebChromeClient`, `WebResourceResponse`,
  `WebResourceError`, `ConsoleMessage` and `RenderProcessGoneDetail`, from AOSP's (each file says what changed): a web
  view runs on one of the host's hidden pages, which the host provides as `app.katari.core.common.web.ExtensionPages`
  and `app.katari.extension.compat.webkit.WebViewPage` drives. It loads URLs with their headers, a `Referer` as the
  load's referrer, and documents at a base URL, runs scripts and hands back their values, gives its pages the objects of
  `addJavascriptInterface` and passes their calls on, asks its client to answer requests, with their `Referer` among the
  headers, and whether it overrides a load the page started or a redirect, and tells its clients of loads, resources,
  titles, errors, HTTP errors, console messages and its renderer's end, on the main looper's thread as Android does. A
  page that closes itself with `window.close()` ends as one whose renderer the system ended, where Android's stays open.
  A page whose certificate fails is told of as such (`SslErrorHandler`, `android/net/http/SslError`), but can't be
  shown: `proceed` throws as the stub does. A visual state callback comes once the page has taken the calls before it,
  as the page is drawn only while a dialog or a virtual display shows it. Its settings' user agent, scripts and images
  reach the page; the rest are kept and read back. Laying the view out gives its page the view's size, and a dialog
  showing the page whole gives the view the page's. A view an extension forgets closes its page once collected. What a
  page nobody sees can't do, such as history, zoom, find or printing, throws as the stub does, and without the host's
  pages so does the constructor, which the host reports as Android's `WebView` missing. The current web view package is
  Chromium at its own version, and there is none without the host's pages. The touch events an extension dispatches to a
  web view reach its page as a touchscreen's input, through the DevTools protocol's, so the page takes them for a
  person's; a stylus or mouse reaches it as a finger.
- `app.katari.extension.compat.webkit.WebViewSupportLibrary` and `org/chromium/support_lib_glue/SupportLibReflectionUtil`:
  the part of Chromium's support library that extensions reach through AndroidX's WebKit library or their own copy of
  it. A script runs at its documents' start or end, in the page's own world or an isolated one, in every frame whose
  site its rules allow; a page's scripts post text to a listener; and a header goes with every web view's requests to
  the sites it is for, unless the page gave the request one of that name. The interfaces in
  `org/chromium/support_lib_boundary` have only the methods called on an extension's own objects. An added script stays
  for as long as its view, a message that isn't text fails in the page, a reply to a script outside an isolated world
  throws as the stub does, and an origin header without a value adds nothing, as it only takes the place of the app's
  name, which Android's web view sends and the host's pages don't.
- `android/view/InputEvent` and `MotionEvent`, with `MotionEvent`'s `PointerCoords` and `PointerProperties`: the events
  an extension builds with `obtain` to dispatch to its web view, their pointers, axes, actions and times, kept in Java
  fields where AOSP keeps them in a native event. Nothing on desktop reports motion. Events hold no history, so batches,
  the historical getters, transforms and parcels throw as the stub does.
- `android/app/Activity`, `ActivityThread`, `Dialog` and `AlertDialog`, `android/view/Window` and `WindowManager`, and
  `android/view/ContextThemeWrapper`, which `Activity` extends: the foreground activity extensions look for to show a
  dialog over, and the dialog. The host launches one activity for the app's window as it opens and destroys it as it
  closes; its lifecycle reaches the application's lifecycle callbacks, and `ActivityThread` (a hidden class) answers
  the reflection extensions use to find an activity resumed before they registered those callbacks. A dialog over a
  running activity opens in the app's window, which the host provides as
  `app.katari.extension.compat.ExtensionDialogs`. With a `WebView` among its views it shows that web view's page, or
  only the part the views around it let through, as extensions show a captcha alone, and nothing else of the views.
  Without one it is a form: the views' texts and text fields in their order, and an `AlertDialog`'s positive and
  negative button. What an extension changes of its views while the dialog shows is shown too. A dialog with nothing
  throws as it is shown, as does one with a picture, a button of its own among its views, a view the form doesn't
  know, or a web view and an `AlertDialog`'s buttons; one that gets any of these while it shows is cancelled. A
  picture to press, alone with a password's field, is left out as the button that shows it, which the app's field has.
  Its `Window` keeps what extensions set on it; the app only hides a dialog whose window's `alpha` is 0 or whose web
  view isn't visible. The user closing it is a back press, which cancels a cancelable dialog; its listeners run on the
  thread it was made on, or on the main looper's for one made on the host's `Dispatchers.Main`.
- `android/hardware/display/DisplayManager` and `VirtualDisplay`, `android/view/Display` and `Surface`,
  `android/app/Presentation`, and `android/media/ImageReader` and `Image`: a virtual display that only its extension
  sees, a dialog drawn on it, which ends with the display, and what it shows read back as RGBA pixels. Only a web view
  that fills the display is drawn, at one pixel for each of the page's and on a surface of the display's size, and only
  the last image is kept until it is read; other content, formats and kinds of display throw.
- `android/os/HandlerThread`, from AOSP's.
- `android/os/LocaleList`: the one language the app runs in.
- `android/app/ActivityManager`: how much memory the computer has, and nothing else.
- `android/media/MediaMetadataRetriever`: the size of the video in an MP4 file on a web server, read from the file's
  header; other files fail as unreadable ones do on Android.
- `android/widget/LinearLayout`, `Button` and `ImageView`, and `android/text/method/PasswordTransformationMethod`:
  what extensions build a dialog's form from. A `LinearLayout` puts its children one after another, without weights or
  gravity, and an `ImageView` only keeps its picture.
- Koin and Suwayomi's config: the copied classes read what the host provides from
  `app.katari.extension.compat.AndroidCompatEnvironment` (`src/main/kotlin`). Installing it also sets the system properties
  Android's runtime sets for an app (`http.agent`, Dalvik's user agent).
- `android.icu`, which has no classes here: converting an apk turns its uses into ones of ICU4J's own `com.ibm.icu`
  (`IcuRedirect` in `jvm-host`), the code Android's are made from.
- SLF4J and kotlin-logging: `android.util.Log` writes to the host's logcat loggers through
  `app.katari.extension.compat.LogcatLog`, and the other copied classes log through `android.util.Log`.

### Changed in copied files

Katari changed these copied files; everything else is as Suwayomi has it.

- Koin and config lookups now read `AndroidCompatEnvironment`: `android/app/Service.java`,
  `android/os/Environment.java`, `xyz/nulldev/androidcompat/androidimpl/CustomContext.java`,
  `androidimpl/FakePackageManager.java` (it knows only the host's own package, and one system feature, the web view,
  where the host has pages for it), `info/ApplicationInfoImpl.kt`,
  `io/AndroidFiles.kt` (the folders are laid out under the host's data and cache folders) and
  `res/BuildConfigCompat.java`.
- `android/os/Build.java`: `IS_DEBUGGABLE` is false, as on a user's phone; `BuildConfigCompat.DEBUG` and
  `ApplicationInfoImpl.debug` likewise.
- `android/os/SystemProperties.java` answers every read as Android does for an unset property.
- `android/os/Build.java`'s device strings are what Android reads from those unset properties, `"unknown"` or empty,
  instead of null, and its ABI lists are empty. Its version is Android 7.0 (API 24), the release the copied `Context`
  comes from, so extensions take the code paths the stand-ins implement; `VERSION_CODES` lists every release up to 36,
  with Suwayomi's wrong value of `O` corrected.
- `xyz/nulldev/androidcompat/androidimpl/CustomContext.java` returns the host's `Resources` instead of null,
  and finds a system service by its class too.
- `android/view/View.java`: `getResources` returns its context's resources, `getParent` the view's parent, and the
  view keeps what is set on it (id, tag, whether it is enabled, shown, clickable or focused, padding, translation,
  layout parameters, scroll bars, content description, click listener), is found by its id or tag, and is measured and
  laid out, as AOSP's does, instead of throwing. What a view posts runs on the main looper at once, where Android
  waits until the view is attached to a window. Nothing is drawn.
- `android/view/ViewGroup.java` and `android/widget/AbsoluteLayout.java` keep their children, measure them and lay them
  out as AOSP's do, always from left to right and without animations.
- `android/graphics/Canvas.java` draws bitmaps, shapes, paths and text as Android does, over Java2D: rotations are in
  degrees, saving keeps the clip too, and a paint's alpha, colour filter, stroke, alignment and bitmap filtering count.
  Shaders, blend modes, shadows and layers are ignored or throw.
- `android/graphics/Paint.java` keeps what is set on it and measures text through `PaintText`. A font's `top` and
  `bottom` are its ascent and descent, as Java doesn't tell how far its tallest glyphs reach.
- `android/graphics/Typeface.java` is a font at a weight and slant, which Java imitates where the font has none.
- `android/text/StaticLayout.java` and `TextLine.java` lay out paragraphs, spans, line spacing and text from right to
  left as AOSP's do. A paragraph takes its direction from its first letter, and the break strategy, hyphenation,
  justification, tab stops and leading margins don't change where lines break. An ellipsis throws.
- `android/text/Html.java`: `fromHtml` gives the text with its paragraphs and line breaks, without styles.
- `dalvik/system/BaseDexClassLoader.java` loads jars only; the host converts extension APKs to jars itself.
- `android/widget/Toast.java` hands its text to the host.
- `android/os/Looper.java`: `prepareMainLooper`, which Android deprecates because the environment creates the main
  looper, delegates to `prepareEnvironmentMainLooper`, which the host, being that environment, calls.
- Logging through `android.util.Log` instead of SLF4J or kotlin-logging: `android/util/Log.java`,
  `android/support/multidex/MultiDex.java`, `dalvik/system/CloseGuard.java`, `service/ServiceSupport.kt`.
- `android/graphics/Bitmap.java`: `compress` passes its quality on for WebP too, `eraseColor` replaces what was there
  instead of drawing over it, and a bitmap is made from colours or filled from a buffer of ARGB_8888 pixels.
- `android/graphics/BitmapFactory.java` returns null for data it can't decode, as Android does, instead of throwing,
  and decodes every picture to ARGB_8888 pixels, keeping a grey one's shades as they are stored or its profile says.
- Java 21 constructs the build's Java 17 target lacks: `android/util/LruCache.java`, `android/graphics/Canvas.java`.
- `@Deprecated` on members whose Javadoc deprecates them (`android/content/Intent.java`,
  `android/content/pm/PackageManager.java`, `android/net/ConnectivityManager.java`, `android/net/NetworkInfo.java`)
  and on Kotlin overrides of deprecated JDBC methods (`db/ScrollableResultSet.kt`).
