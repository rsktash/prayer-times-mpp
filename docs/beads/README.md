# Spec beads (snapshot)

Design/plan beads for this library, extracted from the dhikr-mpp **bd (beads)** tracker
on **2026-06-02**. These are the source-of-truth specs the implementation was built
against — epics with their full task breakdowns, acceptance gates, drift detectors, and
live progress comments, reproduced verbatim.

| Doc | Epic | What it covers |
|-----|------|----------------|
| [dhikr-d1x-extract-publish.md](dhikr-d1x-extract-publish.md) | `dhikr-d1x` | Extracting the prayer-time math from mt-mpp, adding the JS target, vendoring core value types, and dual-channel publishing (Maven + npm → GitHub Packages) on tag `v0.1.0`. |
| [dhikr-bjx-qibla-celestial.md](dhikr-bjx-qibla-celestial.md) | `dhikr-bjx` | The qibla & celestial module — qibla bearing + sun/moon position (topocentric parallax, illumination) and compass-less helpers. Lives in `src/commonMain/kotlin/prayertimes/celestial/`. |

These are a point-in-time snapshot, not a live mirror — the authoritative tracker state
lives in bd. Bead IDs (`dhikr-d1x`, `dhikr-bjx`, …) reference that tracker.
