**Kairn 1.3.4** brings six small changes to the places that used to feel silent: catalog addresses accept what you type, tidy it, and say when they cannot, recent searches sit under the empty search box, loading books and catalogs name their step, a first library load shows placeholder covers, and a backup reports how far along it is.

### Changed

- **Catalog addresses tidy themselves.** Type an address without `http://` or with a stray space and the field shows the cleaned address before you save.
- **Catalog addresses say what is wrong.** When the text has no host at all, the field marks itself with a short message as you leave it, before Save is pressed.
- **Recent searches.** The library search box offers your last five searches as chips while the box is empty, so a repeat search is one tap.
- **Loading names its step.** Opening a book now reads "Opening book…" instead of a bare spinner, and a catalog page says "Loading catalog…" while its first page arrives.
- **Placeholders while the library loads.** On a first open the library draws cover-shaped cells in grid or rows in list, matching the layout that will appear, instead of an empty screen. A catalog page does the same with placeholder rows.
- **Backup progress.** A backup now shows its percentage beside the bar.

**450 unit tests, 0 failures** (391 run, 59 skipped, the screenshot benches), lint 0 errors.
