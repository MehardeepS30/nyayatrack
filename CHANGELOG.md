# Changelog

## v1.0.0 (2026-12-02)

First public release.

### Added
- Redesigned interface: dark maroon theme with cream and gold text, serif headings and a top navigation bar
  (Dashboard, Cases, Hearings, Analytics) plus the Court and people directory.
- Dashboard hero with a review queue of open cases ranked by priority, a registry overview with clickable
  case types, chart cards, a status panel, delay reasons and a priority table.
- In-window pop-up form and toast messages (`Dialogs.java`) instead of system dialog windows.
- Hand-built charts (`Charts.java`), line icons (`Icons.java`) and the scales drawing (`ScalesArt.java`),
  with no chart library.
- 96 JUnit 5 tests that drive every page and check what is stored in the tables, run against a separate
  Oracle test database (`db/setup-test-db.bat`, port 1522) so the demo data is never touched.
- GitHub Actions build that compiles the app and the tests.

### Fixed
- Registering a case no longer reports "Case number already exists" for unrelated failures. A missing court,
  judge, litigant or lawyer now gets its own message, and any other broken rule shows Oracle's own error.
- The toast after registering shows the saved case number, not the raw text typed into the form.
