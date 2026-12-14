# Privacy Policy

_Last updated: December 13, 2026_

Eventide is a tide and marine-conditions Android app. This policy describes what the app stores on your device, what it sends to third-party services, and what the developer does not collect.

## Developer Collection

Eventide does not send personal data to developer-operated servers. The developer uses Google Analytics for Firebase for optional usage measurement and does not run an advertising, account, or telemetry backend for Eventide.

## Optional Usage Analytics

Usage analytics is off by default. You can turn it on or off at any time under **Settings & sources > Usage analytics**. Eventide works the same with analytics off. Turning it off stops collection on that device; it does not delete data already sent to Google.

When enabled, Eventide uses Google Analytics for Firebase to understand when you open a station, view marine conditions, enable a map overlay, create a tide alert, open the trip planner, or add the first Eventide home screen widget. For these custom events, Eventide sends only which action occurred and, for an enabled overlay, whether it was radar, weather, or clouds. The custom events do not contain station names or IDs, device or station coordinates, IP addresses, account IDs, or other user-entered information. Eventide does not provide your device or selected station location to Firebase Analytics.

Google's SDK can collect an app-instance identifier, device and app information, and automatic usage signals such as sessions and app engagement. Eventide disables automatic screen reporting, Android Advertising ID collection, and consent for advertising storage, advertising user data, and ad personalization. Google Analytics may infer approximate geography, such as country or region, from the network IP address of an analytics request, even when granular location and device data collection is disabled. This is separate from the location permission used by the map. See [Google's explanation of how it uses data from apps that use its services](https://policies.google.com/technologies/partner-sites).

## Local App Storage

Eventide stores app data locally on your device so the app can work between launches. This can include:

- Cached NOAA tide station metadata and a last-updated timestamp.
- Recent tide predictions and their download times for use when a refresh fails.
- Your usage analytics preference.
- Favorite stations, home station, tide-alert preferences, and display settings.
- Android system scheduling data needed for tide alert notifications.

You can remove this local data by clearing Eventide's app data or uninstalling the app.

If you add the home screen widget, your home station and its tide information can appear on your device's home screen. The widget periodically requests updated tide and forecast information for that station.

## Location and Station Coordinates

Eventide may request coarse location permission. When granted, the app uses the device location to center the map or help you find nearby tide stations. Eventide does not store your device location on developer servers.

When you view a station, Eventide uses station coordinates or the selected point to request tide predictions, weather forecasts, alerts, map overlays, and marine observations from third-party services.

## Third-Party Services

Eventide makes direct network requests from your device to third-party services. Those services may receive request details such as your IP address, user agent, request time, selected station IDs, map tile requests, and latitude/longitude coordinates needed to answer the request.

Eventide currently uses:

- NOAA CO-OPS for tide station metadata, tide predictions, and supported station observations.
- National Weather Service / weather.gov for forecasts, active alerts, and weather map layers.
- National Data Buoy Center for active buoy metadata and nearby buoy readings.
- NOAA nowCOAST for radar and satellite/cloud map overlays.
- Google Analytics for Firebase for optional usage measurement.
- Google Maps and Google Play services for map display and Android location services.

These services are governed by their own privacy practices and network logging policies.

## Alerts and Notifications

Tide alerts are scheduled by the Android system on your device. Eventide uses your selected station and alert preferences to calculate and show local notifications.

## Contact

Questions about this policy can be sent to:

- jjswigut@gmail.com
