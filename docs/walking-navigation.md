# Walking navigation in Itivio

This change starts from `f5f0ccd`, the fetched `origin/main` baseline. See [walking research](walking-research.md) for the product comparison and primary sources.

## Baseline audit

| Area | Baseline failure and cause |
|---|---|
| Planning | Transitous returned both public transport and direct walks. Detailed steps could lack street names or turns. With only a leg polyline, the walking screen offered one stretch before arrival. Gaps between step polylines also shifted the instruction distances because the route length counted the gaps and the instruction offsets did not. |
| Progress | Each fix selected the nearest segment anywhere on the route. A crossing or adjacent return path could move one fix past several turns. Off-route state reset progress and the route split to the start. |
| Location | The matcher received accuracy, course, and speed but lacked the measurement age. A single lateral fix or unreliable course could trigger deviation. Cached fixes could become inputs on resume. MapLibre retained the last fix across lifecycle changes. |
| Map | The puck showed the measured position while the complete line used a signed lateral offset. One position could shift future crossings and endpoints away from the provider's geometry. The endpoint layer cached by journey ID and could keep an old start after a route replacement. |
| Reroute | A timer polled the last position while the deviation flag was set. A late response could represent a position the rider had already left. The response key tracked the destination but omitted the origin and route geometry. |
| Arrival | The remaining distance could fall to zero as soon as a fix projected to the end of the line. The app had no confirmed arrival state or explicit handoff to the itinerary. |
| Reopen | Navigation saved an ID and leg index. The planner restored the request and recalculated. A different result ID caused the walking entry to fall back. Tracked departure and reroute state stayed in memory. |

The route planner still uses the MOTIS pedestrian profile and speed options. Footpaths, crossings, steps, lifts, and entrances depend on the provider's mapped graph and response details. Walking estimates use the selected leg's planned speed and remaining route distance. During a deviation, the estimate describes the retained route. It excludes time to get back to that route. The itinerary continues to own the train selection and other transit legs.

## Design and thresholds

1. Validate each monotonic location fix. The guidance accepts finite coordinates with a reported horizontal accuracy up to 25 m and a fix age below eight seconds. It ignores out-of-order fixes. An implausible displacement needs three consistent measurements over at least two seconds before it can establish a new location.
2. Match near the previously accepted route position. The search covers up to 35 m either side based on elapsed time. A displacement deadband limits movement from location noise. When the local match fails, two compatible observations over at least one second can acquire or reacquire a branch. A nearby competing branch holds progress unless travel direction or a clear match at the route start resolves it.
3. Hold progress during a noisy fix or temporary detour. Three fixes over at least five seconds outside the greater of 16 m and accuracy plus 8 m confirm deviation. Two supported fixes in the inner corridor allow rejoin. Clear backward movement along the route updates remaining distance.
4. Reroute only while the deviation is supported by a fresh fix in the foreground. The view model shares the leg, path, and phase as one state. It throttles requests to one per 20 seconds within the active session. Each candidate must be a single walking leg near the latest position and must end near the same planned destination. A changed route, platform, lost fix, rejoin, or background transition invalidates the request.
5. Confirm arrival with three matched fixes over at least two seconds. Each fix needs accuracy of 12 m or better, a match within the final 12 m of the route, and physical proximity to both the route end and selected destination. The status stays complete until the rider leaves the walk. A pass through the arrival area can qualify if it meets these conditions. The app leaves the decision to continue to the rider.
6. Draw the full path on the provider's geometry. Split it at the accepted route progress. Use the accepted measured point for the marker and camera centre. Retain north-up, manual pan, recenter, and overview. The walk state and fixes stay in memory.

The local search uses the cumulative route distances to find the first relevant segment with binary search. The usual update projects only onto nearby segments. Acquisition and rejoin can scan the full route. The matcher has no access to adjacent street topology. It limits the effect of a noisy or ambiguous fix by keeping the last accepted progress.

| Policy | Reason and cost |
|---|---|
| Eight-second age limit | A cached point can be many steps behind the rider. Expiry stops using it for the map and network recovery. A gap in updates holds the last accepted progress. |
| Inner and outer corridors | The inner corridor admits a supported match. The wider outer corridor delays a reroute during a sidewalk crossing or short GPS drift. A narrow parallel street can look like the intended path. |
| Motion and duration evidence | A single point or compass reading cannot establish a large relocation or trigger a reroute. This delays recovery after a real sudden change. |
| Arrival envelope | The final route slice and physical proximity to the selected destination must agree. A route ending at an entrance well away from the stop pin can require manual return to the itinerary. |
| Replacement limits | A single request and a cooldown bound concurrent work. A late response is accepted only if its early route still serves the latest fix near the intended leg. Offline recovery retains the existing route. |

The distances and time windows are initial engineering values. Android accuracy is probabilistic. The thresholds need calibration with ground-truth traces that include narrow parallel streets, covered stations, urban canyons, and slow walkers. An overlapping path with indistinguishable fixes may keep guidance waiting until a later fix separates the paths.

## Acceptance and coverage

| Scenario | Expected result | Check |
|---|---|---|
| Starts mid-route and walks at different speeds | Match within 5 m in the synthetic trace once acquired; remain guided, then latch arrival | `WalkNavigationTest` |
| Three minutes stopped, then crosses the street | Keep accepted along-distance in the stopped trace; make no detour transition during the crossing | `WalkNavigationTest` |
| Missed turn or parallel street | Hold progress until the deviation is confirmed; preserve progress until rejoin or replacement | `WalkNavigationTest` |
| Self-crossing, close switchback, route shortcut | Do not skip turns at a crossing; resolve reverse branches with movement; allow confirmed rejoin ahead | `WalkNavigationTest` |
| Turns back | Remaining distance increases and the algorithm detects backtracking; forward progress clears it | `WalkNavigationTest` |
| Late fix, poor reception, or isolated GPS jump | Reject the fix for progress and arrival; expire recent guidance when fixes stop | `WalkNavigationTest`, `WalkNavigationViewModelTest` |
| Briefly passes destination or stops near an offset entrance | Keep the walk open unless arrival is supported by the selected endpoint and route | `WalkNavigationTest` |
| Offline, empty response, or stale response | Keep the current route; retry on a fresh fix after 20 seconds; discard cancelled or displaced results | `WalkNavigationViewModelTest` |
| Background, reopen, platform change, or another walk leg | Pause outstanding work; retain in-memory arrival on resume; discard the previous route when the leg changes | Domain and view-model tests |
| Screen and map | Check arrival, off-route state, header, remaining route, and camera on a device; screenshot tests cover the Compose panel | Android checks |

## Validation results

- Unit and Robolectric tests passed, with 368 tests and zero failures. The walking suite has 29 focused geometry, trace, and view-model tests.
- The self-crossing trace compares both matchers at the same fix. Independent nearest-segment projection jumps more than 200 m ahead. The continuity-based matcher stays within 5 m of the expected position.
- Light and dark walking screenshots pass at normal and large font sizes. The original references cover the instruction card and off-route banner.
- The full debug pipeline passed. It compiled Kotlin, ran the tests and lint, and built all four debug APKs. Android lint reported zero errors and 11 warnings. The warnings cover dependency updates, system widget attributes, and URI extension suggestions.

### Android smoke test

This device smoke used the earlier visual treatment. An isolated debug package ran on Android 15 redroid. Transitous returned a 970 m walking route from Tour Eiffel to Trocadéro. The walking panel first waited for a fix. A sustained simulated deviation led to a 1.2 km replacement walk to the same destination. The overview exposed Recenter, and the compass control switched to north-up. Android removed the 500 ms location subscription when the app went to the background. On return, the panel kept the replacement route, waited for location, and resumed turn guidance with fresh fixes. A short sequence changed the remaining distance from 1.2 km to 1.1 km and advanced the next instruction. Closing directions returned to the original 970 m itinerary.

This smoke used Android's fused test provider and public landmark coordinates. Arrival, extended walks, and poor signal scenarios used deterministic tests. Physical GPS accuracy, battery use, and spoken accessibility were outside the device smoke.

## Boundaries

This change guides one selected walking leg of an itinerary at a time. The rider can skip a walk or choose a later one from the itinerary. Itivio does not plan or reorder arbitrary walking waypoints, resume saved walks offline after process death, add voice guidance, or identify entrances by camera. A longer replacement walk can cause a missed connection. The app keeps the original transit itinerary so the rider can choose a full replan if needed. Itivio cannot determine the correct floor from horizontal GPS alone.
