import cct, time
def c(s): cct.c(s); time.sleep(0.15)
G = 332
c(f'fill {G} 4 0 {G+4} 8 4 minecraft:air')
c(f'setblock {G} 6 2 powergrid:generator_clutch facing=west')
c(f'setblock {G+1} 6 2 powergrid:generator_induction_rotor axis=x')
c(f'setblock {G+2} 6 2 powergrid:generator_induction_rotor axis=x')
c(f'setblock {G+3} 6 2 powergrid:generator_commutator facing=east')
for z in (1, 3):
    for x in (G+1, G+2):
        c(f'setblock {x} 6 {z} powergrid:winding axis=x,axis_along_first=false')
for y in (5, 7):
    for x in (G+1, G+2):
        c(f'setblock {x} {y} 2 powergrid:winding axis=x,axis_along_first=true')
c(f'fill {G} 4 0 {G+3} 4 4 minecraft:stone')
c(f'fill {G+1} 5 1 {G+2} 5 1 minecraft:stone')
c(f'fill {G+1} 5 3 {G+2} 5 3 minecraft:stone')
# analog redstone into the clutch from below: redstone block + 4 dust = level 11
c(f'setblock {G} 5 2 minecraft:stone')
c(f'setblock {G} 5 0 minecraft:redstone_block')
