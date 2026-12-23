# Road-circuity calibration against real driving routes

**Date:** 23 December 2026. **By:** Ng Shao Ern (Member 5).
**Question:** is the generic 1.3 road-circuity factor correct for UM? Device testing showed
FSKTM to KK13 at an estimated 1.9 km while the real drive is 3.3-6.1 km.

## Method

Every location in `docs/locations.json` (79 with coordinates) was routed to three
representative destinations (FSKTM, Faculty of Engineering, KL Gate) using the public
OSRM demo server (`router.project-osrm.org`), which returns real road-network driving
distances. 234 origin-destination pairs were queried; the raw data is in
`route-circuity-calibration.csv`.

47 pairs produced factors above 4.5 or below 1.0 (one-way systems and u-turn loops in
the routing graph, e.g. Engineering to KL Gate via the federal highway ramps). These
are routing artifacts, not real commutes, and were excluded - leaving **187 valid pairs**.

## Result

| Group | n | Median factor | Mean factor |
|---|---|---|---|
| All valid pairs | 187 | **1.83** | 2.07 |
| Both points in campus | 110 | 1.88 | 2.13 |
| Cross-campus / off-campus | 77 | 1.78 | 1.98 |

The generic 1.3 factor underestimates UM routes by roughly 40%. The calibrated
**1.8** factor (median 1.83) is used by `Haversine.estimateRoadDistanceKm`,
`Co2CalculationService`, and the SQL matching/completion functions
(migration `20261223000027_road_circuity_calibration.sql`).

Example: FSKTM to KK13 - Haversine 1.44 km, OSRM road distance 2.97-3.5 km
(factor ~2.1-2.4), previously estimated at 1.9 km with the old factor.

## Limitations

- Routes are to/from three hubs, not every pair combination (234 of 79x78 pairs);
  a full matrix or a production routing API would refine further.
- OSRM's demo server uses the global OSM road network; local one-way changes may
  lag real-world signage.
- Direction matters (one-way roads): factors are asymmetric for some pairs.
