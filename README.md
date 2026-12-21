# Map Organiser

A tool for orienteering athletes to generate an HTML grid of their events from the ORIS system (Czech Orienteering Federation Information System). The grid includes QR codes for easy access to event details.

## Installation

1. Download the latest JAR file from the [GitHub Releases](https://github.com/tomhula/map-organiser/releases) page.
2. Make sure you have Java 21 or newer installed on your system.

## Usage

Set the required `MAPYCOM_API_KEY` environment variable to your [Mapy.com API key](https://developer.mapy.com/rest-api-mapy-cz/api-key/), then run the application:

```bash
export MAPYCOM_API_KEY="your-api-key"
java -jar map-organiser-1.0-SNAPSHOT.jar [options] <registration_number>
```

### Arguments and options

- `registration_number` (required): Your ORIS registration number
- `--event-grid <file>` (optional): Path to the event grid HTML file (default: `event_grid.html`)
- `--region-index <file>` (optional): Path to the region index HTML file (default: `region_index.html`)
- `--map-index <file>` (optional): Path to the map index HTML file (default: `map_index.html`)
- `--from-date <YYYY-MM-DD>` (optional): Ignore all events before the specified date. Numbering is assigned before filtering, so retained events keep the numbers they would have if all events were included.

### Example

```bash
export MAPYCOM_API_KEY="your-api-key"
java -jar map-organiser-1.0-SNAPSHOT.jar \
  --event-grid my_grid.html \
  --region-index my_regions.html \
  --map-index my_maps.html \
  --from-date 2025-01-01 \
  ABC1234
```

This will:
1. Fetch all events for the user with registration number ABC1234 from ORIS
2. Ignore events from before 1 January 2025 while preserving numbering based on all events
3. Generate an HTML event grid with event information and QR codes
4. Generate a region index and a map index
5. Save the results to `my_grid.html`, `my_regions.html`, and `my_maps.html`

## Output

The application generates three HTML files:

- **Event grid** (`event_grid.html` by default): one cell per event with the event number, date, name, place, and a QR code linking to the ORIS event page
- **Region index** (`region_index.html` by default): events grouped by region and place, with clickable event numbers
- **Map index** (`map_index.html` by default): events grouped by map, with clickable event numbers

## Data sources and attribution

This tool uses the [Mapy.com REST API](https://developer.mapy.com/rest-api-mapy-cz/) for geocoding (reverse-geocoding event coordinates and geocoding place names).

[![Mapy.com](https://api.mapy.com/img/api/logo.svg)](https://mapy.com/)

Map data © [Seznam.cz a.s. and others](https://api.mapy.com/copyright).

## License

MIT License

Copyright (c) 2024 Tomáš Hůla

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
