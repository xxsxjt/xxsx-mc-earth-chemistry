# Changelog

## [0.5.0] - 2026-12-09
### Visual & 3D Model Overhaul
- Replaced all flat `cube_all` blocks with sculpted multi-part 3D JSON models (`lab_bench`, `distillation_column` idle/active, `electrolysis_cell`, `leaching_vat` empty/filled) with `HORIZONTAL_FACING`, `noOcclusion()`, custom `VoxelShape`s, and ambient boiling/spark/acid-fume particles.
- Hand-redrew all 9 item sprites (distinct crystal clusters, glazed apothecary jar, assay dishes, Erlenmeyer acid flask, pH litmus ribbon) and custom block face textures in Vanilla+ JAPPA 16x16 pixel art.
### Gameplay Depth
- `acid_flask` now splashes forward on regular right-click (corrosive Poison + Weakness II + magic acid damage + particle cloud).
- `neutralizing_salve` cures Poison/Wither/Hunger/Weakness and restores +4 HP with herbal heal particles.
- Filled `leaching_vat` corrodes living entities stepping into open acid unless sneaking.


All notable changes to `xxsx-mc-earth-chemistry` are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Standardized bilingual documentation (`README.md` + `README.zh-CN.md`) and repository governance files (`NOTICE.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CHANGELOG.md`).
- Baseline summary: Earth: Chemistry (地球：化学) — NeoForge 26.1.2 Hydrometallurgy, Distillation & Reagents Mod.
