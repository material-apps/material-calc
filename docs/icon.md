# App icon

Material Calc app icon: finalized per DESIGN.md.

## Concept

A rounded calculator body with a display bar and a 3x3 key grid, in the
Material Symbols Rounded feel and Material 3 Expressive shape language. The
filled silhouette with even-odd cutouts stays legible at launcher sizes and
tints cleanly for themed icons. The mark is derived from Material Calc itself,
not from the Material Apps organization mark.

## Geometry

- Canvas: 108 x 108 dp adaptive-icon viewport, centered at (54, 54).
- Masked viewport: 72 dp; safe-zone circle: 66 dp diameter (radius 33 dp).
- Glyph bounds: x 30..78 and y 27..81 (48 x 54 dp); rounded body corners are
  radius 10 dp and reach ~32 dp from center, inside the 66 dp safe circle and
  the 72 dp masked viewport.
- Body: rounded rectangle, 48 x 54 dp, corner radius 10 dp.
- Display: 34 x 9 dp pill cutout at x 37..71, y 34..43, corner radius 4.5 dp.
- Keys: 3 x 3 circles, radius 3.2 dp, centers at x 42 / 54 / 66 and
  y 54 / 63 / 72.

## Colors

- Background plate: `@color/ic_launcher_background` = `#FFC107` (brand seed
  yellow), identical in light and dark (`values/` and `values-night/`).
- Foreground mark: `#1B1B1F` (on-yellow dark ink), single-color fill.
- Monochrome layer: `#000000`, single-color fill left for the launcher to tint.
- Display and keys are even-odd holes so the plate color shows through.

## Files

- `app/src/main/res/drawable/ic_launcher_foreground.xml` — adaptive foreground
  vector (single tintable path with even-odd cutouts).
- `app/src/main/res/drawable/ic_launcher_monochrome.xml` — themed icon layer
  with the same geometry and fill.
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` and
  `ic_launcher_round.xml` — `<adaptive-icon>` layers referencing
  `@color/ic_launcher_background`,
  `@drawable/ic_launcher_foreground`, and
  `@drawable/ic_launcher_monochrome`.
- `app/src/main/res/values/colors.xml` and `values-night/colors.xml` — plate
  color resource in both themes.
- `fastlane/metadata/android/en-US/images/icon.png` — 512 x 512 store icon,
  rendered with Pillow from the same geometry on the `#FFC107` plate.
- `fastlane/metadata/android/en-US/images/featureGraphic.png` — 1024 x 500
  store feature graphic, rendered with Pillow using the same mark on the
  `#FFC107` tile, the bundled Inter Bold font, and the collection palette.
- `fastlane/metadata/android/en-US/images/phoneScreenshots/` — left empty
  until real app screenshots are captured; no mock screenshots are shipped.

## Layers

- **Background**: solid color resource `ic_launcher_background` (`#FFC107`) in
  both light and dark configurations, matching the collection's color-resource
  pattern; no gradient drawable.
- **Foreground**: one vector path on the 108 dp viewport, containing the body
  and even-odd holes for the display and nine keys; all artwork is inside the
  safe zone.
- **Monochrome**: the same path and holes in `#000000`; Android's themed-icon
  system applies the launcher tint, so the layer is not pre-tinted.

The organization mark reference `icons/material-apps/material-apps.svg` (at the
workspace root, or `../icons/material-apps/material-apps.svg` from the
repository root) is for Material Apps only and must not ship as the app icon.
The only bundled PNG in the APK remains
`app/src/main/res/drawable-nodpi/ic_material_apps.png` for the About page.
