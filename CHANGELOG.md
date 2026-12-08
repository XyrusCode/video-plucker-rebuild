# Changelog

All notable changes to Video Plucker Rebuild are documented here.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

This repository is a fresh project built on the OpenCode Mobile chassis (MIT).
The chassis is attributed in [README](README.md) and [NOTICE](NOTICE); its own
release history is not carried over here.

## [0.3.0] - 2026-12-08

### Added
- Inline Single/Batch input on the Pluck screen, with per-link analysis,
  per-item pluck and Pluck all. The field clears once every batch item has
  been plucked.
- Video thumbnails in the analyze preview, queue rows and bookmark rows.
- A bundled yt-dlp extractor plugin for VK, loaded through `--plugin-dirs`.

### Changed
- VK Saved reads the Watch Later route.
- TikTok impersonation warnings are no longer classified as a stale engine.

### Fixed
- Job ids include a random suffix, so a batch cannot overwrite a job started
  in the same millisecond.

## [0.2.0] - 2026-12-07

- First public release of the rebuild.