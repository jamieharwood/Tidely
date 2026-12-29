# Tidely privacy policy

Last updated: 29 December 2026

Tidely shows astronomical tide predictions for a shore you choose. There are no accounts, ads, or analytics.

## Data stored on the device

The app stores the selected shore (name and coordinates), recent shores, metric or imperial units, an optional Tidely backend URL, and home-screen widget pins in local app storage. Uninstalling the app removes this data.

## Location

On phones and tablets, **Use my location** asks for coarse or fine location only when you tap that button. Coordinates stay on the device except when they are sent to a place-name lookup or, if you set one, your own Tidely backend. Fire TV does not ask for location.

## Network requests

Tide predictions on the Android app are computed on the device from the bundled Neaps / Open Waters harmonic database. The app uses the network when you:

- search for a place, which sends the search text to Open-Meteo Geocoding and, if needed, Nominatim (OpenStreetMap)
- reverse-geocode a coordinate, which sends latitude and longitude to Nominatim
- set an optional Tidely backend URL, which then sends latitude, longitude, units, and search text to that server

Those services see your IP address. Tidely does not operate a public account server for the Android app.

## Tide data

Predictions are astronomical only and are not for navigation. Station attribution is shown in the app.

## Contact

Questions about this policy can be sent to the developer through the Tidely repository.
