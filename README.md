# Lettuce Base Finder (Fabric 26.2)

## Build
Put these files (including the .github folder) in a new GitHub repo. Open Actions, wait for the build,
download lettuce-base-finder-jar, and put the jar in mods/ with Fabric API.

## Use
1. /lbf seed <number>
2. Make a singleplayer world with that seed (default world type). Stand at the coordinates you want to check.
3. /lbf generate 10   (radius in chunks; wait for "Done")
4. Join the server, go to the same area, press B.

Green = added, red = missing, yellow = swapped.
/lbf miny 8 | /lbf range 6 | /lbf seedcheck
