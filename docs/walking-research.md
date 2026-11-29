# Walking navigation research

Checked 2026-11-28. This note records public product documentation and source repositories that can inform itivio’s walking view. It does not record live app tests.

## Evidence labels

- **Documented** means a vendor help page or project repository states the behavior.
- **Inferred** means a design implication for itivio, based on the documented behavior.
- **Tested** means exercised in a running app on a device. No competitor app was tested for this note. WebSkrap fetched the linked public pages; that checks the page text, not the app behavior.

## Findings

### Google Maps

**Documented.** Google Maps shows route alternatives in gray and lets users select one before navigation. Its general navigation help documents turn-by-turn guidance, route controls, and notices about a better route. The help covers multiple travel modes. It does not publish a pedestrian reroute threshold, a model for parallel paths, or the conditions for arrival. The Android accessibility help documents detailed instructions during walking navigation. [Google Maps Android navigation](https://support.google.com/maps/answer/3273406?hl=en&co=GENIE.Platform%3DAndroid) · [Google Maps accessibility](https://support.google.com/maps/answer/6396990?co=GENIE.Platform=Android)

**Inferred for itivio.** A route should remain legible while the user decides whether to follow it, browse the map, or rejoin after a detour. Itivio makes the selected transit connection the endpoint of recovery. Other walking routes remain an itinerary planning choice.

**Developer evidence.** Google's Android Navigation SDK separates location updates, remaining time and distance, route changes, and arrival at waypoints. An app can advance to the next waypoint after arrival. The SDK reference limits road snapping to driving mode. It does not disclose the Google Maps consumer app's walking matcher. Google also documents that its developer walking routes can lack sidewalk or path detail. [Android navigation events](https://developers.google.com/maps/documentation/navigation/android-sdk/events) · [Location callback reference](https://developers.google.com/maps/documentation/navigation/android-sdk/reference/com/google/android/libraries/navigation/RoadSnappedLocationProvider.LocationListener) · [Walking travel mode](https://developers.google.com/maps/ai/maps-experience-agent-tools/reference/rest/Shared.Types/RouteTravelMode)

**Implication for itivio.** Keep route progress, the user marker, and the itinerary handoff distinct. Confirming physical arrival at a station entrance should leave the traveler in control of when to proceed to the platform or board.

### Apple Maps

**Documented.** Apple supports walking-specific spoken turn instructions, including maneuvers such as stairs, in supported regions. The route preview can avoid hills, stairs, or busy roads. Apple also documents two camera-related walking options: “Raise to View” overlays immersive turn instructions on the camera, while “Enhanced” uses the camera and motion sensors to improve the estimated position and facing direction. Apple says Enhanced can be disabled to reduce battery use. A route overview and a list of upcoming turns are available while following walking directions. Spoken guidance needs internet and Precise Location, and feature availability varies by region.

Sources: [walking directions and camera options](https://support.apple.com/guide/iphone/get-walking-directions-iph8eae299d1/ios), [route overview and turn list](https://support.apple.com/guide/iphone/view-a-route-overview-or-a-list-of-turns-iph1b3553719/ios), [spoken direction settings](https://support.apple.com/guide/iphone/change-how-you-hear-spoken-directions-iphd3c85c193/ios).

**Inferred for itivio.** Treat camera-aided position correction and camera-based visual instructions as different features. The first can help keep the blue dot and heading stable without making the camera view the main navigation screen. Itivio already reads location and compass locally; any camera mode would need a separate case, permission, battery, privacy, and accessibility review.

### Google Maps visual positioning

**Documented.** Google’s Lens in Maps (the current help name for the walking camera feature) uses the phone camera to orient the user and show directions in the real world. It depends on Street View coverage, a supported region, a compatible ARKit/ARCore device, outdoor use, and suitable lighting and visible buildings or signs. Google also explains uncertainty in the blue-dot position: the pale blue circle shows the possible area, and a smaller circle means higher confidence. Its location help lists Lens as one way to calibrate low-accuracy positioning; the camera instructions recommend looking at buildings and signs across the street.

Sources: [Lens in Maps requirements and use](https://support.google.com/maps/answer/9332056?hl=en&co=GENIE.Platform%3DAndroid), [blue-dot accuracy and calibration](https://support.google.com/maps/answer/2839911?hl=en&co=GENIE.Platform%3DAndroid), [Google’s walking guidance accessibility page](https://support.google.com/maps/answer/6396990?co=GENIE.Platform%3DAndroid).

Google's engineering account describes testing visual localization with Street View and machine learning to improve location and orientation where GPS and a compass struggled. The public write-up does not specify the consumer app's current deployment or its GPS-only fallback. [Google Research visual localization](https://research.google/blog/using-global-localization-to-improve-navigation/)

The accessibility page documents detailed voice guidance during walking navigation, including distance to the next turn. It does not document camera positioning as a replacement for voice guidance or screen-reader support.

**Inferred for itivio.** Expose location uncertainty when it matters. Do not let the route line imply that the GPS fix is exact. Camera-based visual positioning is coverage-dependent and requires a camera view, so it is a poor default for a privacy-focused app. A confidence cue, heading fallback, and recenter control can help without uploading camera data or depending on Street View coverage.

### Citymapper

**Documented.** Citymapper describes walking turn-by-turn directions with next step, distance, and street name; automatic rerouting after a detour; north-up, compass-following, and 3D map views; and headphone voice directions. It offers Fast and Main Roads route choices. Its global routing article describes an overview toggle, route-linked map and instruction list, contextual zoom, ETA and distance progress, and rerouting. The same article claims steep-hill avoidance, pedestrian-zone priority, and step-free routing with accessible entrances in transit-connected trips.

Sources: [walking turn-by-turn feature](https://citymapper.com/news/2266/turn-by-turn-directions-for-walking), [global walking routing](https://content.citymapper.com/news/2521/our-global-walk-routing).

These are Citymapper product statements. In particular, the “global” and accessibility statements are not independent coverage audits.

### Mapy.com

**Documented.** Mapy.com lists walking profiles for Fast, Outdoor, Outdoor with via ferratas, Running, and Sport stroller. It supports visual and voice instructions, alternative routes, offline navigation after downloading map data, and automatic recalculation when current traffic or closures require it. The help page describes that recalculation generally; it does not specify what happens after a pedestrian leaves the planned route.

Source: [Mapy.com navigation help](https://help.mapy.com/navigation/).

**Inferred for itivio.** Keep a small number of meaningful walking preferences. A stroller profile and a wheelchair profile represent different constraints. Do not use one as a proxy for the other.

### HERE WeGo

**Documented.** HERE WeGo’s support page lists walking among its supported modes. It documents adding stops before or during navigation and switching between 3D/compass-following and 2D/north-up views. Its help text reviewed here does not specify walking off-route behavior or pedestrian accessibility constraints.

Sources: [HERE WeGo Routing & Navigation support](https://help.here.com/faq/routing_and_navigation), [HERE WeGo product page](https://www.here.com/products/wego).

### Komoot

**Documented.** Komoot makes off-route state visible by changing the planned route line’s color. Its help page says online automatic rerouting attempts to return the walker to the planned route. Offline navigation keeps the original route and reports that the user is off-route, without calculating a replacement. Sparse map data can prevent rerouting; hiking deviations can route back to a mapped path instead of finding a direct shortcut. Komoot’s route planner supports ordered intermediate waypoints and custom waypoints with a name, description, and category. Its mobile app shows saved places during navigation only when they are added to the route as waypoints.

Sources: [Navigation FAQ](https://support.komoot.com/hc/en-us/articles/10605424981402-Navigation-FAQ), [advanced route planning and custom waypoints](https://support.komoot.com/hc/en-us/articles/10268757747738-Advanced-route-planning), [places during navigation](https://support.komoot.com/hc/en-us/articles/10194677488026-Places-and-Saved-places), [route planner waypoint behavior](https://www.komoot.com/help/routeplanner).

**Inferred for itivio.** An off-route state should preserve the destination and planned itinerary. When recalculation is unavailable or fails, keep the original route visible and say what the user can do. Itivio currently recalculates the walk to the end of that walk leg and keeps the later journey legs. The project docs note that a longer replacement walk can cause the user to miss a connection. Show that risk in the itinerary state; do not present the new walk as if the transit timing stayed valid. This is a design implication, not a Komoot-specific claim.

### Organic Maps and OsmAnd

**Documented.** Organic Maps describes itself as an open-source, offline map app with OpenStreetMap data and turn-by-turn walking guidance with voice prompts. The public repository includes the Android, iOS, routing, and map code. Its README does not define a stable off-route recalculation contract, so this research does not claim one.

Sources: [Organic Maps repository and feature overview](https://github.com/organicmaps/organicmaps).

OsmAnd documents offline walking routes, configurable navigation profiles, voice prompts, map behavior, route settings, and intermediate destinations. Its navigation setup supports adding destinations and switching routing profiles. Its route docs distinguish routing modes where recalculation is enabled or disabled, but the public pages reviewed here do not give one default off-route policy for all walking profiles.

Sources: [OsmAnd navigation settings](https://osmand.net/docs/user/navigation/guidance/navigation-settings/), [route preparation](https://osmand.net/docs/user/navigation/setup/route-navigation/), [OsmAnd routing types](https://osmand.net/docs/user/navigation/routing/osmand-routing/).

**Inferred for itivio.** Open-source apps are useful for studying offline map and routing behavior, but the larger map and routing systems do not fit this app’s current architecture by default. Itivio already gets transit itineraries from MOTIS and uses Android location locally for the walking view. Keep the walking view thin unless offline pedestrian routing becomes a requirement.

### MOTIS OSR

**Documented.** The MOTIS Project’s OSR repository describes a memory-efficient, multi-profile, OpenStreetMap street router for pedestrian, bicycle, and car routing. Its README describes extracting routing data and running a backend. That establishes OSR as a street-network routing engine. It does not establish that Transitous’ production instance uses OSR for every leg, nor that the public MOTIS journey API accepts arbitrary intermediate points during active guidance.

Source: [MOTIS Project OSR repository](https://github.com/motis-project/osr).

Itivio’s current architecture sends journey planning to the Transitous MOTIS API. Its walking view makes no request during normal progress; “Plan a new route” sends a new plan request. The current MOTIS request contract includes pedestrian speed and wheelchair profile options for itinerary planning. These are documented in [the project architecture](architecture.md).

**Inferred for itivio.** OSR is relevant to server-side street routing and pedestrian cost profiles, not the Android camera or location-matching layer. A walking-only recovery request that preserves the remaining transit itinerary needs an API contract for that use case; do not assume the existing whole-journey planning endpoint provides it. If recovery asks MOTIS for a whole new journey from the current point, that is a different behavior from restoring the user to the original walk or preserving later legs.

## Positioning and map matching

Android describes horizontal accuracy as an estimated radius at 68% confidence. A point beyond that radius can still be the correct location. The estimated bearing and speed have separate errors. MapLibre preserves the Android monotonic age of each fix and retains the last measurement when collection stops. Use its age to reject a fix on resume, and require several compatible observations before acting. [Android Location](https://developer.android.com/reference/android/location/Location) · [MapLibre Android location conversion](https://github.com/maplibre/maplibre-compose/blob/v0.20.0/lib/location/src/androidMain/kotlin/org/maplibre/compose/location/LocationMeasurement.android.kt)

Newson and Krumm use the likelihood of a GPS observation and the plausibility of the path between consecutive observations. They evaluated vehicle traces on a road network. Itivio can use the same two kinds of evidence over its planned polyline. The paper does not validate this app's corridor, arrival, or time thresholds. A pedestrian HMM over an offline street graph could reason about alternate sidewalks and paths. It would require a graph, route topology, more computation, and field data to evaluate. [Hidden Markov Map Matching Through Noise and Sparseness](https://www.microsoft.com/en-us/research/wp-content/uploads/2016/12/map-matching-ACM-GIS-camera-ready.pdf)

## Practical implications for itivio

These are **inferences**, grounded in the documented behavior above and the existing app architecture.

1. Keep north-up and follow-heading as explicit map states. Always provide a visible recenter action after a manual map gesture. Apple’s camera and motion correction and Google’s camera-based orientation both show that the location dot and heading can need help; neither makes camera directions a required default.
2. Show the current location’s uncertainty honestly. Do not snap the marker to the route line. A route can run along the street center while the person walks on one side, and snapping can show the wrong side.
3. Keep maneuver guidance and itinerary continuity together. Preserve the next instruction, distance to the maneuver, remaining walk distance/time, destination, and the route back to the transit itinerary. A turn list or overview should remain available without ending navigation.
4. Treat deviations as a visible state. Say that the user is off-route and show distance from the route when the fix is good enough. State whether itivio is still showing the original walk or has calculated a replacement walk.
5. Separate recovery actions. Returning to the original walk, recalculating only the walk to the same connection, and replanning the entire journey have different effects on later transit legs. Itivio currently recalculates the walk to its endpoint and retains the later legs; a slower replacement walk can make a connection infeasible. Keep that itinerary consequence visible.
6. Keep accessibility claims tied to data. Step-free routing needs mapped step, ramp, and entrance data. A wheelchair setting in a transit planner does not prove that each street segment is accessible. Voice directions also do not replace screen-reader labels and focus behavior.
7. Avoid camera guidance in the first implementation. Apple and Google document camera-assisted features, but they need platform support, coverage, permissions, battery, and a separate interaction design. Itivio can first rely on location confidence, heading fallback, voice/TalkBack labels, and clear route continuity.
8. Make failure useful. Komoot documents that offline or sparse map coverage can block rerouting. If itivio cannot calculate recovery, keep the original walk and itinerary and offer a deliberate next action instead of hiding the failure.

## Comparison with Itivio

| Reference | What Itivio applies | Remaining difference |
|---|---|---|
| Google Maps | Keep the location estimate separate from the route and separate arrival from the next navigation action. | No camera localization, spoken guidance, or consumer algorithm parity measurement. |
| Apple Maps | Keep the turn list and route overview available during guidance. | No immersive camera view or hill and road preference controls. |
| Citymapper | Keep turn guidance and automatic recovery within a public transport itinerary. | No Main Roads profile, live sharing, or access-point guidance guarantee. |
| HERE WeGo and Mapy.com | Keep north-up and route overview as explicit controls. | Routes come from Transitous online. The app has no waypoint editor or separate outdoor profiles. |
| Organic Maps and OsmAnd | Keep route progress local and preserve the route during a fix gap. | The app carries no offline street graph or per-profile deviation controls. |
| Komoot | Preserve the chosen leg destination and keep the existing route when recalculation fails. | The app can replace the whole walk to that destination. It offers no ordered waypoint planner or offline reroute. |

## Scope and limits

The sources describe product behavior, not independent accuracy or safety tests. Feature availability can vary by region, device, map coverage, and connection. This note does not benchmark route quality, GPS error, reroute timing, or screen-reader operation in the named apps. It does not establish the internal production routing stack used by Transitous. No app behavior was tested on a phone.
