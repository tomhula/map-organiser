# Name and Address Resolution

## Event -> Region

Try the following sources in order. The first source that yields a region is used:

1. **Event coordinates** — reverse geocode the event's coordinates.
2. **Parent coordinates** — if the event has a parent event, reverse geocode the parent's coordinates.
3. **Event place** — geocode `event.place`.
4. **Parent place** — if the event has a parent event, geocode the parent's `place`.

For each geocoding result, extract the region as follows:

- If the region is Prague, use the last occurrence of `regional.municipality_part` ("část Prahy").
- Otherwise, use the first occurrence of `regional.region` (the `okres`) and strip the `okres ` prefix.

If none of the sources resolves a region, the result is `null`.

## Event -> Place name

The place name is used in the region index under its region. Try the following sources in order:

1. **Event place** — use `event.place`.
2. **Event coordinates** — reverse geocode the event's coordinates and use the first occurrence of `regional.municipality` ("obec").
3. **Parent coordinates** — if the event has a parent event, reverse geocode the parent's coordinates and use the first occurrence of `regional.municipality` ("obec").

If none of the sources resolves a place name, the result is `null`.
