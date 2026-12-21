Implement these changes:

1. Make the code more readable. Don't use Maps, Pairs etc everywhere, but replace them with classes.
2. Make the grid.ftlh div.cell-container a <a> tag that hrefs with target=_blank to the event page. The event page url is like this: https://oris.ceskyorientak.cz/Zavod?id={event.id}. Add the url in code. Make sure to remove any <a> default styling.
3. Order events by event.date ascending.
4. Make map index include all events for particular map (because there may be multiple events with the same map. Just like the region index.)
5. Sort the region index (both regions and places) by the Czech Collator.
6. In the indexes, also sort the event numbers by the number ascendingly.
7. In the indexes, make the numbers clickable (<a>) so they reference to the event page, same rules as 2.
