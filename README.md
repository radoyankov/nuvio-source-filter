# 🧩 Nuvio Source Filter (Morphe Patches)

Morphe patches for **Nuvio Mobile** (`com.nuvio.app`).

## ❓ About

Adds an on-the-fly **Stream Filter** floating button and dialog to Nuvio's movie and TV episode stream selection screen (phone, tablet, and in-player switcher) supporting:

- **Resolution** (`All`, `4K / 2160p`, `1080p`, `720p`, `480p / SD`)
- **Max file size** (`Any`, `≤ 2 GB` to `≤ 50 GB`)
- **Dynamic range** (`Any`, `HDR / DV`, `SDR Only`)
- **Cached debrid streams only**
- **Keyword filter** (e.g. `HEVC`, `REMUX`, `ATMOS`)
- **Persistent preferences** saved across sessions with instant in-place filtering

### How to use these patches

Click the button below, or manually add this repo URL to Morphe Manager: https://github.com/radoyankov/nuvio-source-filter

<a href="https://morphe.software/add-source?github=radoyankov/nuvio-source-filter">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.0](https://github.com/radoyankov/nuvio-source-filter/releases/tag/v1.0.0)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**1 patch** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Nuvio**](PATCHES.md#nuvio-comnuvioapp) | 1 | `1.1.0-beta.12` | [`com.nuvio.app`](https://play.google.com/store/apps/details?id=com.nuvio.app) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

Nuvio Source Filter Patches are licensed under the [GNU General Public License v3.0](LICENSE)
