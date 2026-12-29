# lettuce base finder

shows you stuff that isnt supposed to be there (or is supposed to be and isnt). 26.2, fabric.

**dont use this on unseen you walnuts.** you will get banned and i will laugh.

## setup

annoying part, you only do it once

1. find your user folder, go to `.lettucebasefinder/server` (make it if its not there)
2. put the fabric server launcher in it (the `fabric-server-something.jar` one)
3. make a `mods` folder in there, throw in fabric api and this mod
4. also put both in your normal mods folder
5. join a server, hit B, put the seed in
6. it makes an `eula.txt`. change it to `eula=true` if you agree to mojangs eula, restart

## using it

hit B, type seed, wait a bit (first time is slow, chill)

green = someone placed it
red = someone broke it
yellow = someone swapped it

nothing under y 8 shows up because anti xray makes it look like a christmas tree. `/lbf miny -64` if your server doesnt have that.

if the server fakes its seed do `/lbf seedcheck`

trees glow sometimes. idk. trees.

## building

push to github, run the action, grab the jar. if it breaks send me the actual error, not "it broke"
