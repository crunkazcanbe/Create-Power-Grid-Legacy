"""Completion pass: rebuild the x=332 water-wheel plant as upstream's self-excited generator (generator_2 ponder) with a
Device Connector on the field winding, generator housings, voltage gauge and a lamp. Existing wheels / redstone stay."""
import cct, time
def c(s): cct.c(s); time.sleep(0.12)
# clear the old generator side (and the old gear train so Create Legacy+ rebuilds the kinetic network from scratch)
c('fill 330 4 -1 341 10 6 minecraft:air')
c('fill 332 5 -1 332 5 0 minecraft:stone')
c('fill 330 3 -1 341 3 6 minecraft:concrete 8')
c('fill 326 3 -1 329 3 3 minecraft:water')
time.sleep(1)
# supports + gear train (wheel line 324..329 at y4 z0, axis x)
c('fill 330 3 0 331 3 0 minecraft:stone')
c('setblock 330 4 0 create:cogwheel_large axis=x')
c('setblock 330 5 1 create:cogwheel_small axis=x')
c('setblock 331 5 1 create:cogwheel_large axis=x')
c('setblock 331 6 2 create:cogwheel_small axis=x')
c('fill 331 4 1 331 4 3 minecraft:stone')
c('setblock 331 5 3 minecraft:stone')
c('fill 332 4 1 336 4 3 minecraft:stone')
c('setblock 332 5 2 minecraft:stone')
# generator: clutch (redstone from the side keeps the coupling inside the wheels' capacity), 2 rotors, commutator
c('setblock 332 6 2 powergrid:generator_clutch facing=west')
c('setblock 333 6 2 powergrid:generator_induction_rotor axis=x')
c('setblock 334 6 2 powergrid:generator_induction_rotor axis=x')
c('setblock 335 6 2 powergrid:generator_commutator facing=east')
c('setblock 335 5 2 minecraft:stone')
for x in (333, 334):
    for z in (1, 3):
        c(f'setblock {x} 5 {z} minecraft:stone')
        c(f'setblock {x} 6 {z} powergrid:winding axis=x,axis_along_first=false')
    c(f'setblock {x} 5 2 powergrid:winding axis=x,axis_along_first=true')
    c(f'setblock {x} 7 2 powergrid:winding axis=x,axis_along_first=true')
# housings join the 4 windings into one field coil (upstream generator_housing corners)
c('setblock 334 5 1 powergrid:generator_housing facing=south,up=true')
c('setblock 334 5 3 powergrid:generator_housing facing=north,up=true')
c('setblock 334 7 1 powergrid:generator_housing facing=south,up=false')
c('setblock 334 7 3 powergrid:generator_housing facing=north,up=false')
c('setblock 333 5 0 minecraft:stone')
c('setblock 333 6 0 powergrid:device_connector facing=south')
# load: voltage gauge + light fixture on stone pillars east of the commutator
c('fill 337 4 1 337 4 3 minecraft:stone')
c('setblock 337 5 1 powergrid:voltage_gauge facing=west')
c('setblock 337 5 3 powergrid:light_fixture 1')
time.sleep(1)
for w in ['335 6 2 1 333 6 0 0', '333 6 0 1 335 6 2 0', '335 6 2 0 337 5 1 0', '335 6 2 1 337 5 1 1',
          '335 6 2 0 337 5 3 0', '335 6 2 1 337 5 3 1']:
    print(cct.c('powergrid wire ' + w + ' wire', quiet=True)); time.sleep(0.3)
print(cct.log(6))
