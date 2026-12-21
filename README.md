# Map Organiser

A tool for orienteering athletes to generate an HTML grid of their events from the ORIS system (Czech Orienteering Federation Information System). The grid includes QR codes for easy access to event details.

## Installation

1. Download the latest JAR file from the [GitHub Releases](https://github.com/tomhula/map-organiser/releases) page.
2. Make sure you have Java 21 or newer installed on your system.

## Usage

Run the application with the following command:

```bash
java -jar map-organiser-1.0-SNAPSHOT.jar <registration_number> [output_file]
```

### Parameters

- `registration_number` (required): Your ORIS registration number
- `output_file` (optional): Path to the output HTML file (default: `event_grid.html`)

### Example

```bash
java -jar map-organiser-1.0-SNAPSHOT.jar ABC1234 my_events.html
```

This will:
1. Fetch all events for the user with registration number ABC1234 from ORIS
2. Generate an HTML grid with event information and QR codes
3. Save the result to `my_events.html`

## Output

The generated HTML file contains a grid with the following information for each event:
- Event number
- QR code linking to the event page on ORIS
- Map name
- Event date
- Event name
- Event location

## Data sources and attribution

This tool uses [Nominatim](https://nominatim.org/) for geocoding (reverse-geocoding event locations and searching for place names), which is powered by [OpenStreetMap](https://www.openstreetmap.org/) data.

Map data © OpenStreetMap contributors. The data is available under the [Open Database License](https://opendatacommons.org/licenses/odbl/) and is retrieved from <https://www.openstreetmap.org/copyright>.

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
