package com.triprecorder.app

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TripRouteMapScreen(
    tripId: String,
    repository: TripRepository,
    onBack: () -> Unit
) {
    var locationPoints by remember {
        mutableStateOf(emptyList<LocationPoint>())
    }

    var stops by remember {
        mutableStateOf(emptyList<StopRecord>())
    }

    var photos by remember {
        mutableStateOf(emptyList<TripPhotoRecord>())
    }

    LaunchedEffect(tripId) {
        locationPoints = repository.getLocationPoints(tripId)
        stops = repository.getStops(tripId)
        photos = repository.getAllTripPhotos(tripId)
    }

    val routeJson = remember(locationPoints) {
        JSONArray().apply {
            locationPoints.forEach { point ->
                put(
                    JSONArray().apply {
                        put(point.latitude)
                        put(point.longitude)
                    }
                )
            }
        }.toString()
    }

    val stopsJson = remember(stops) {
        JSONArray().apply {
            stops.forEach { stop ->
                if (stop.latitude != null && stop.longitude != null) {
                    put(
                        JSONObject().apply {
                            put("lat", stop.latitude)
                            put("lon", stop.longitude)
                            put("title", stop.type.name)
                        }
                    )
                }
            }
        }.toString()
    }

    val photosJson = remember(photos) {
        JSONArray().apply {
            photos.forEach { photo ->
                if (photo.latitude != null && photo.longitude != null) {
                    put(
                        JSONObject().apply {
                            put("lat", photo.latitude)
                            put("lon", photo.longitude)
                        }
                    )
                }
            }
        }.toString()
    }

    val html = remember(routeJson, stopsJson, photosJson) {
        buildMapHtml(
            routeJson = routeJson,
            stopsJson = stopsJson,
            photosJson = photosJson
        )
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(onClick = onBack) {
                Text("Back")
            }

            Text(
                text = "GPS: ${locationPoints.size}  Stops: ${stops.size}  Photos: ${photos.size}",
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true

                    settings.cacheMode = WebSettings.LOAD_DEFAULT

                    settings.allowFileAccess = false
                    settings.allowContentAccess = true

                    webViewClient = WebViewClient()

                    // Allow the HTML page to request OSM tiles.
                    settings.mixedContentMode =
                        WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                    loadDataWithBaseURL(
                        "https://triprecorder.local/",
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL(
                    "https://triprecorder.local/",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        )
    }
}

private fun buildMapHtml(
    routeJson: String,
    stopsJson: String,
    photosJson: String
): String {

    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport"
      content="width=device-width,
               initial-scale=1.0,
               maximum-scale=1.0,
               user-scalable=yes">

<style>
html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    overflow: hidden;
    background: #eeeeee;
}

#map {
    position: relative;
    width: 100%;
    height: 100%;
    overflow: hidden;
    touch-action: none;
}

.tile {
    position: absolute;
    width: 256px;
    height: 256px;
    user-select: none;
    pointer-events: none;
}

#overlay {
    position: absolute;
    left: 0;
    top: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
}

.route {
    fill: none;
    stroke: #1976D2;
    stroke-width: 5;
    stroke-linejoin: round;
    stroke-linecap: round;
}

.start {
    fill: #2E7D32;
    stroke: white;
    stroke-width: 3;
}

.end {
    fill: #C62828;
    stroke: white;
    stroke-width: 3;
}

.stop {
    fill: #FF9800;
    stroke: white;
    stroke-width: 2;
}

.photo {
    fill: #7B1FA2;
    stroke: white;
    stroke-width: 2;
}

#message {
    position: absolute;
    left: 10px;
    bottom: 10px;
    padding: 8px 12px;
    background: rgba(255,255,255,0.9);
    border-radius: 6px;
    font-family: sans-serif;
    font-size: 12px;
    z-index: 1000;
}

#attribution {
    position: absolute;
    right: 4px;
    bottom: 2px;
    background: rgba(255,255,255,0.8);
    padding: 2px 4px;
    font: 10px sans-serif;
    z-index: 1001;
}
</style>
</head>

<body>

<div id="map">
    <div id="tiles"></div>

    <svg id="overlay">
        <polyline id="route"
                  class="route"
                  points="">
        </polyline>

        <g id="markers"></g>
    </svg>

    <div id="message">Loading map…</div>

    <div id="attribution">
        © OpenStreetMap contributors
    </div>
</div>

<script>

const route = $routeJson;
const stops = $stopsJson;
const photos = $photosJson;

const TILE_SIZE = 256;

const map = document.getElementById("map");
const tilesLayer = document.getElementById("tiles");
const overlay = document.getElementById("overlay");
const routeElement = document.getElementById("route");
const markers = document.getElementById("markers");
const message = document.getElementById("message");

let zoom = 10;
let centerLat = 0;
let centerLon = 0;

let offsetX = 0;
let offsetY = 0;

let dragging = false;
let lastX = 0;
let lastY = 0;

function clamp(value, min, max) {
    return Math.max(min, Math.min(max, value));
}

function lonToWorldX(lon, z) {
    const n = Math.pow(2, z);
    return (lon + 180) / 360 * n * TILE_SIZE;
}

function latToWorldY(lat, z) {
    const n = Math.pow(2, z);

    const latRad = lat * Math.PI / 180;

    const mercator =
        Math.log(
            Math.tan(Math.PI / 4 + latRad / 2)
        );

    return (
        (1 - mercator / Math.PI) / 2
    ) * n * TILE_SIZE;
}

function worldToScreen(lat, lon) {

    const worldX = lonToWorldX(lon, zoom);
    const worldY = latToWorldY(lat, zoom);

    const centerX =
        lonToWorldX(centerLon, zoom);

    const centerY =
        latToWorldY(centerLat, zoom);

    return {
        x: worldX - centerX +
           map.clientWidth / 2 +
           offsetX,

        y: worldY - centerY +
           map.clientHeight / 2 +
           offsetY
    };
}

function calculateZoom(points) {

    if (points.length === 0) {
        return 5;
    }

    let minLat = 90;
    let maxLat = -90;
    let minLon = 180;
    let maxLon = -180;

    points.forEach(p => {

        minLat = Math.min(minLat, p[0]);
        maxLat = Math.max(maxLat, p[0]);

        minLon = Math.min(minLon, p[1]);
        maxLon = Math.max(maxLon, p[1]);
    });

    const width = map.clientWidth;
    const height = map.clientHeight;

    for (let z = 18; z >= 3; z--) {

        const x1 = lonToWorldX(minLon, z);
        const x2 = lonToWorldX(maxLon, z);

        const y1 = latToWorldY(minLat, z);
        const y2 = latToWorldY(maxLat, z);

        const routeWidth = Math.abs(x2 - x1);
        const routeHeight = Math.abs(y2 - y1);

        if (
            routeWidth < width * 0.75 &&
            routeHeight < height * 0.75
        ) {
            return z;
        }
    }

    return 3;
}

function calculateCenter(points) {

    let minLat = 90;
    let maxLat = -90;
    let minLon = 180;
    let maxLon = -180;

    points.forEach(p => {

        minLat = Math.min(minLat, p[0]);
        maxLat = Math.max(maxLat, p[0]);

        minLon = Math.min(minLon, p[1]);
        maxLon = Math.max(maxLon, p[1]);
    });

    centerLat = (minLat + maxLat) / 2;
    centerLon = (minLon + maxLon) / 2;
}

function clearTiles() {

    while (tilesLayer.firstChild) {
        tilesLayer.removeChild(
            tilesLayer.firstChild
        );
    }
}

function drawTiles() {

    clearTiles();

    const centerWorldX =
        lonToWorldX(centerLon, zoom);

    const centerWorldY =
        latToWorldY(centerLat, zoom);

    const topLeftWorldX =
        centerWorldX -
        map.clientWidth / 2 -
        offsetX;

    const topLeftWorldY =
        centerWorldY -
        map.clientHeight / 2 -
        offsetY;

    const startTileX =
        Math.floor(topLeftWorldX / TILE_SIZE) - 1;

    const startTileY =
        Math.floor(topLeftWorldY / TILE_SIZE) - 1;

    const endTileX =
        Math.floor(
            (topLeftWorldX + map.clientWidth) /
            TILE_SIZE
        ) + 1;

    const endTileY =
        Math.floor(
            (topLeftWorldY + map.clientHeight) /
            TILE_SIZE
        ) + 1;

    const maxTile =
        Math.pow(2, zoom);

    for (
        let tx = startTileX;
        tx <= endTileX;
        tx++
    ) {

        for (
            let ty = startTileY;
            ty <= endTileY;
            ty++
        ) {

            if (ty < 0 || ty >= maxTile) {
                continue;
            }

            let wrappedX =
                ((tx % maxTile) + maxTile) %
                maxTile;

            const img =
                document.createElement("img");

            img.className = "tile";

            img.src =
                "https://tile.openstreetmap.org/" +
                zoom + "/" +
                wrappedX + "/" +
                ty + ".png";

            img.draggable = false;

            img.style.left =
                (
                    tx * TILE_SIZE -
                    topLeftWorldX
                ) + "px";

            img.style.top =
                (
                    ty * TILE_SIZE -
                    topLeftWorldY
                ) + "px";

            img.onerror = function() {
                this.style.display = "none";
            };

            tilesLayer.appendChild(img);
        }
    }
}

function drawRoute() {

    routeElement.setAttribute(
        "points",
        route.map(p => {

            const pos =
                worldToScreen(
                    p[0],
                    p[1]
                );

            return pos.x + "," + pos.y;

        }).join(" ")
    );
}

function addCircle(
    x,
    y,
    radius,
    cssClass
) {

    const circle =
        document.createElementNS(
            "http://www.w3.org/2000/svg",
            "circle"
        );

    circle.setAttribute(
        "cx",
        x
    );

    circle.setAttribute(
        "cy",
        y
    );

    circle.setAttribute(
        "r",
        radius
    );

    circle.setAttribute(
        "class",
        cssClass
    );

    markers.appendChild(circle);
}

function drawMarkers() {

    while (markers.firstChild) {
        markers.removeChild(
            markers.firstChild
        );
    }

    if (route.length > 0) {

        const start =
            worldToScreen(
                route[0][0],
                route[0][1]
            );

        addCircle(
            start.x,
            start.y,
            9,
            "start"
        );

        if (route.length > 1) {

            const end =
                worldToScreen(
                    route[route.length - 1][0],
                    route[route.length - 1][1]
                );

            addCircle(
                end.x,
                end.y,
                9,
                "end"
            );
        }
    }

    stops.forEach(stop => {

        const pos =
            worldToScreen(
                stop.lat,
                stop.lon
            );

        addCircle(
            pos.x,
            pos.y,
            7,
            "stop"
        );
    });

    photos.forEach(photo => {

        const pos =
            worldToScreen(
                photo.lat,
                photo.lon
            );

        addCircle(
            pos.x,
            pos.y,
            6,
            "photo"
        );
    });
}

function render() {

    drawTiles();
    drawRoute();
    drawMarkers();

    message.innerText =
        route.length +
        " GPS points • " +
        stops.length +
        " stops • " +
        photos.length +
        " photos";
}

function initialise() {

    if (route.length === 0) {

        message.innerText =
            "No GPS points available";

        return;
    }

    calculateCenter(route);

    zoom =
        calculateZoom(route);

    render();
}

map.addEventListener(
    "touchstart",
    function(e) {

        if (e.touches.length !== 1) {
            return;
        }

        dragging = true;

        lastX = e.touches[0].clientX;
        lastY = e.touches[0].clientY;
    },
    { passive: true }
);

map.addEventListener(
    "touchmove",
    function(e) {

        if (!dragging ||
            e.touches.length !== 1) {
            return;
        }

        const x =
            e.touches[0].clientX;

        const y =
            e.touches[0].clientY;

        offsetX += x - lastX;
        offsetY += y - lastY;

        lastX = x;
        lastY = y;

        render();
    },
    { passive: true }
);

map.addEventListener(
    "touchend",
    function() {
        dragging = false;
    }
);

map.addEventListener(
    "wheel",
    function(e) {

        e.preventDefault();

        const oldZoom = zoom;

        if (e.deltaY < 0) {
            zoom = Math.min(18, zoom + 1);
        } else {
            zoom = Math.max(3, zoom - 1);
        }

        if (oldZoom !== zoom) {
            offsetX = 0;
            offsetY = 0;
            render();
        }
    },
    { passive: false }
);

window.addEventListener(
    "resize",
    function() {
        render();
    }
);

initialise();

</script>

</body>
</html>
""".trimIndent()
}