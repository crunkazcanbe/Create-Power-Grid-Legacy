"""Water-wheel power plant for the play-test: 6 Create water wheels -> 2 gear stages (x4) -> Power Grid generator -> lamps."""
import cct, time
X = 330
def c(s): cct.c(s); time.sleep(0.15)
c(f'fill {X-12} 3 -10 {X+20} 3 12 minecraft:concrete 8')
c(f'fill {X-12} 4 -10 {X+20} 12 12 minecraft:air')
# stream trench under the wheels
c(f'fill {X-7} 2 -8 {X} 2 6 minecraft:stone')
c(f'fill {X-8} 3 -8 {X-8} 3 6 minecraft:stone')
c(f'fill {X+1} 3 -8 {X+1} 3 6 minecraft:stone')
c(f'fill {X-7} 3 -8 {X} 3 6 minecraft:air')
c(f'fill {X-7} 3 6 {X} 3 6 minecraft:stone')
c(f'fill {X-6} 4 0 {X-1} 4 0 create:water_wheel facing=east')
for x in range(X-7, X+1):
    c(f'setblock {x} 3 -4 minecraft:flowing_water')
# gear stage 1: large cog on the wheel line, small cog diagonal (y+1, z+1)
c(f'setblock {X} 4 0 create:cogwheel_large axis=x')
c(f'setblock {X} 5 1 create:cogwheel_small axis=x')
# stage 2
c(f'setblock {X+1} 5 1 create:cogwheel_large axis=x')
c(f'setblock {X+1} 6 2 create:cogwheel_small axis=x')
# generator line along x at y6 z2
G = X + 2
c(f'setblock {G} 6 2 powergrid:generator_clutch facing=west')
c(f'setblock {G+1} 6 2 powergrid:generator_induction_rotor axis=x')
c(f'setblock {G+2} 6 2 powergrid:generator_commutator facing=east')
for z in (1, 3):
    for x in range(G, G + 3):
        c(f'setblock {x} 6 {z} powergrid:winding axis=x,axis_along_first=false')
for y in (5, 7):
    for x in range(G, G + 3):
        c(f'setblock {x} {y} 2 powergrid:winding axis=x,axis_along_first=true')
# support pillars so nothing floats
c(f'fill {G} 4 1 {G+2} 4 3 minecraft:stone')
