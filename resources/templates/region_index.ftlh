<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>Region Index</title>
    <style>
        *
        {
            padding: 0;
            margin: 0;
            box-sizing: border-box;
        }

        body
        {
            max-width: 1000px;
            font-size: 7px;
        }

        h1
        {
            margin-bottom: 10px;
            text-align: center;
        }

        h2
        {
            font-size: 1.2em;
        }

        a
        {
            text-decoration: none;
            color: inherit;
        }

        .entry
        {
            display: flex;
            justify-content: space-between;
            position: relative;
        }

        .entry::before
        {
            content: "";
            position: absolute;
            top: 75%;
            left: 0;
            right: 0;
            border-bottom: 1px dotted #aaa;
            z-index: 0;
        }

        .topic
        {
            background: white;
            padding-right: 8px;
            position: relative;
            padding-left: 10px;
        }

        .pages
        {
            background: white;
            padding-left: 8px;
            z-index: 1;
        }
    </style>
</head>
<body>
<h1>Rejstřík podle oblasti</h1>
<#list regionIndex.sections as section>
    <h2>${section.region!"~Neznámá oblast"}</h2>
    <#list section.places as place>
        <div class="entry">
            <div class="topic">${place.place!"~Neznámé místo"}</div>
            <div class="pages">
                <#list place.events as event>
                    <a href="${event.url}" target="_blank">${event.number}</a><#sep>, </#sep>
                </#list>
            </div>
        </div>
    </#list>
</#list>
</body>
</html>
