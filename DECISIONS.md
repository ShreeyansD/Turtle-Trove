**Name:** Shreeyans Dodda <br>
**Twist:** My twist will is a shop appearing between levels and after deaths where the player can purchase upgrades. 

This twist is the right size because the shop consists of three upgrades (faster swim speed, +1 max health, longer invincibility after a hit), all of which change gameplay in a noticeable way and each have three tiers that stack. Its tests check that buying an affordable upgrade works as intended, the different tiers increase in price and max out properly, an unaffordable purchase will fail, and buying every level of all three upgrades maxes the whole shop.  
Note on plan change: My original twist was a boss fight with multiple phases. I switched to a shop because it was faster to complete under time constraints. 

## Decomposition 

| #  | Step                                                        | Oracle      | 
|----|-------------------------------------------------------------|-------------|
| 1  | Turtle sprite appears/is animated                           | eyes        |
| 2  | Arrow-key movement, turtle faces direction of travel        | eyes        |
| 3  | Reef floor and ceiling from coral sprites, pixel hitboxes   | eyes 
| 4  | Horizontal scrolling camera, level wider than the window    | eyes        |
| 5  | Rocks serving as obstacles, pixel hitboxes                  | eyes        |
| 6  | Jellyfish and Swordfish patrol enemies                      | test + eyes |
| 7  | Shells, key, and gate that opens with the key               | test + run  |
| 8  | Title screen/win and lose screens, restart                  | test + eyes |
| 9  | Level transitions, N skip key                               | run         |
| 10 | Eel chase enemy                                             | run + test |
| 11 | Twist, part 1: Shop rules (prices, upgrades, buy rules)     | test + eyes |
| 12 | Twist, part 2: shop screen between levels and deaths        | eyes + run  |
| 13 | Twist, part 3: upgrades change play, reset on restart       | test + eyes |
| 14 | Polish (adjusting enemy/object positions, fonts, and colors)| eyes        |
| 15 | JUnit tests and README                                      | run         |      

## Tour 

| Requirement                                          | Where to see it                                                                                                                              | 
|------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|
| Two or more kinds of opponents                       | Jellyfish drift up and down (levels 1+), <br> Swordfish patrol right to left and vice versa (levels 1+), <br> and eels chase you (levels 2+).|
| Three kinds of things in the world                   | Reef and rocks block you, collectible shells are used as currency, and the key opens the gate.                                               |
| Three stages                                         | Levels 1 to 3. Press N to skip to the next level. The map gets longer and enemies get faster as levels progress.                             |                                         |
| Animation                                            | The user's character, as well as all enemies, have multiple frames, <br> of animation, and the exit doors are also animated to rise upward.  |
| Twist                                                | After each level and death you can purchase upgrades in a shop (swim speed, +1 max health, longer invincibility).                            |                            |

## Entries

### Entry 1 - Step 2: Arrow-key movement, turtle faces direction of travel <br>
**Prompt:** “The turtle sits on a screen but I cant move it. Let me move it using KeyListener with the arrow keys, moving smoothly when it is held, and diagonally when two are held. It should face left or right based on its last horizontal direction, play its walk aniation while moving, and go back to idle animation when I stop. It must stay inside the window. Speed should be the same regardless of frame rate. Keep movement rules in a class that does not use Swing for testing pursposes.” <br>
**Result:** ACCEPTED; Added a MovementState class that had direction, held-key state, the direction the turtle was facing, speed, and clamped the turtle to the window. AnimatedSprite was modified, replacing the single image sprite with the ones for both idle and walking animations, and the loop in GamePanel was rewritten to allow for smooth forward, backward, and diagonal travel. <br> 
**Verified by:** Ran the program and moved the turtle backward, forward, and diagonally, ensuring that the turtle moves smoothly and faces the direction of travel for all directions. <br>
**Went wrong:** Nothing went wrong, everything compiled and behaved correctly. <br> 

### Entry 2 - Step 3: Reef floor and ceiling from coral sprites, pixel hitboxes <br>
**Prompt:** “The turtle currently sits on a plain blue background. Add a reef along the bottom of the window and another hanging from the top upside down, made from the sprites coral_1.png to coral_15.png. Draw them at 5x with accurate pixels, a mix of different corals, slightly overlapping but not noisy. Bottom corals rest on the bottom edge of the screen. Top corals hang from the top edge, flipped vertically. The turtle collides with the corals when the coral art is actually drawn, and the turtle's own collision box is a tighter box around its visible body, not the whole 144 px frame.” <br>
**Result:** ACCEPTED; Reef class was added which includes all the artwork. It sets the scale and coral counts and loads all of the PNGs. The CoralArt class was also added, which includes a cropped version of the coral image with just the pixels, and the Coral class draws the corals with accurate pixels. For hitboxes, some small classes were created: SolidWorld, CollisionMap, and AlphaMask, which looks at all the pixels in the image, decides if they are part of the coral, and uses that to determine how the hitbox should be created. <br> 
Verified by:** Ran the program and collided with the corals on the floor and ceiling, ensuring I cannot go past them or inside of them. <br>
**Went wrong:** Nothing went wrong, everything compiled and behaved correctly. <br>

### Entry 3 - Step 4: Horizontal Scrolling With Camera Follow <br>
**Prompt:** “Make the level wider than the window, about 3 times the window width, so the turtle swims left to right through it. The camera follows the turtle horizontally: the turtle stays near the center of the screen while the reef scrolls past, but the camera stops at the start and end of the level so no empty space shows. The reef floor and ceiling with its corals extend through the whole level. The turtle still cannot leave the level or pass through the corals.“ <br>
**Result:** ACCEPTED; GamePanel was modified. A wider level was created by multiplying the width by a level width factor (3 for the first level) meaning the level would be 3 times longer than the visible screen. playerMovement.setWorldBounds(levelWidth, getHeight()) ensures the player is allowed to swim the full level but not past it, updateCamera() centers the turtle horizontally, and g2d.translate(-camerax, 0), shifts the drawings as horizontal scrolling is engaged, creating a swimming look. <br> 
**Verified:** Ran the game and swam to the other edge of the world using my character. I ensured that scrolling was smooth and the entire world shifted as I moved, while the turtle was at the center of the screen. <br>
**Went wrong:** Nothing went wrong, everything compiled and behaved correctly. <br>

### Entry 4 - Step 5: Rock Obstacles <br>
**Prompt:** “Add rocks to level 1. rock_1.png has a pointed spike and rock_2.png is a blocky pillar. Both are my own drawings with transparent backgrounds. Some rocks rise from the bottom reef and some hang from the top reef, drawn as a vertical flip of the same image. Mix both rock types, alternating along the level so the turtle has to swim above, below, or between them. Draw them at about 6x with sharp pixels, and let each rock have its own scale so some are taller than others. They scroll with the world like the reef. The turtle collides with each rock where the rock is actually drawn (same pixel accurate approach as the corals), and there is always a gap of a few excess pixels in addition to the turtle's height in pixels so the turtle can swim through, along the whole level. Put rock positions and gap rules in a class that does not use Swing.” <br>
**Result:** ACCEPTED; It first added a RockLayout class that allowed for the placement of rocks by taking multiple parameters, like x/y coords, width, height, scale, etc. as well as many methods to get these parameters and decide when they could be placed. It then added a RockArt class that read the images and identified their pixel count accurately, and a Rock class that allowed for the building and drawing of rocks, based off of the RockArt class. Finally, Reef and GamePanel were modified so the rocks would render and scroll with the rest of the reef. All of these classes worked together to create the rocks in the game. <br>
**Verified by:** Ran the game, observed that the rocks were placed correctly, and the hitboxes were accurate by running into the rocks and making sure my character didn’t clip into them. <br>
**Went wrong:** Nothing went wrong, everything compiled and behaved correctly. <br>

### Entry 5 - Step 6 (Swordfish part): Swordfish Enemy <br>
**Prompt:**  Add a swordfish enemy. It should spawn in on the right side of the screen and only start moving after the user presses an arrow key for the first time. It starts on the right and moves toward the left, in between the rocks and corals. Once it reaches the furthermost left side, it turns around and goes back all the way to the right side. It does this continously. Use swordfish_walk.png. It has 4 frames and the entire image is 192x48. <br>
**Result:** REJECTED the first diff, it created the Swordfish class but included AWT imports in it, which I wanted to be window-free so it could be unit tested. At this time, I noticed the Jellyfish class also had AWT imports, so I repromoted it to create a base class, refactor Jellyfish to extend it, and add Swordfish as a subclass so AWT only lives in the base class and both enemy classes no longer had AWT. It implemented these changes and created an AnimatedEnemy base class, with Swordfish and Jellyfish extending it. This also saves more code in the long run as I add more enemies. <br>
**Verified by:** I checked the classes, both files included AWT before the change but not after the change. After the change, to double check, I asked Zoo Code to verify the subclasses were window free, and asked it to create JUnit tests based on these subclasses without the use of windows or image files, all of which passed. Everything compiled correctly after the change as well. <br> 
**Went Wrong:** Spec gap. I forgot to mention specifically in the prompt I did not want AWT in the logic classes, and I also forgot to tell it this for the Jellyfish class earlier, which I didn’t realize until now. <br>

### Entry 6 - Step 7 (Shells part): Shell collectables <br>
**Prompt:** “There is a new asset called seashellV0. It consists of 40 shells, 10 shells in rows of 4, and the entire image is 160x64. Place them around the map, not inside of reefs or rocks, allow me to adjust the coordinates, and when the player picks them up, a score counter should go up in value. You do not have to use all 40, you may use the same shell up to 3 times.” <br>
**Result:** ACCEPTED; Added a Seashell class containing the properties/methods you could use on a seashell and then updated GamePanel to instiante the seashells, check if the hitboxes were overlapping with anything (reefs or rocks), increment the score counter by one whenever the player collects the seashell, and place all of the seashells, with coordinates for each that I could adjust manually if needed. <br>
**Verified by:** Ran the program, played through the game, noted that whenever I collected a seashell, the score counter went up, and all seashells were accessible to the player. <br>
**Went wrong:** Nothing went wrong, everything compiled and behaved correctly. <br>

### Entry 7 - Step 10: Eel Enemy <br>
**Prompt:** “Add an eel to levels 2 and 3 that swims toward the turtle, slower than a turtle. It starts out near the top or bottom (near the reef) and begins to chase you when you get close. Touching it costs health, using existing invincibility. It uses eel_idle.png with 4 frames and the entire thing is 192x48, and eel_walk.png with 6 frames and the whole thing is 288x48. Similar to the swordfish, the eel should not clip into any rocks, barriers, or coral.” <br>
**Result:** ACCEPTED originally, then edited. An Eel.java class was created without any AWT imports, extending the AnimatedEnemy class from Step 6. It created the chase behavior, aggro radius, a showIdle() hook that swapped between idle and walk sheets, and rock/coral/barrier avoidance. It then instianted these eels in the GamePanel class and updated them every tick. However, after running it myself I noticed that if I went around a rock while an eel was chasing me, the eel would ram itself into the rock instead of pathfinding around it to chase me. I added a followup prompt asking it to resolve this behavior and accepted the changes. A steering based mechanism was implemented, where each tick, it would check if it was heading into an obstacle, and if it was, it fans out on either side of the obstacle. <br>
**Verified by:** Ran the program, played through the game, noted that whenever I went around a rock while the eel was chasing me, it would ram itself into the rock. <br>
**Went wrong:** Spec gap. In the original prompt I said to make the eel not clip into any rocks, barriers, or coral, and it did that, but I did not ensure accurate pathfinding so it would chase me while weaving around the obstacles. <br>

## Asset Credits

- Turtle, jellyfish, swordfish, and eel sprites: CraftPix.net, https://craftpix.net/freebies/octopus-jellyfish-shark-and-turtle-free-sprite-pixel-art/
- Coral sprites (Free demo version): itch.io, https://rehandev.itch.io/500-pixel-underwater-plants-corals-clams
- Key sprite: itch.io, https://stationsupply.itch.io/treasure-icons-48px-free-sample
- Rocks: Drawn by me in Piskel, https://www.piskelapp.com
- Gate (end of level barrier) and padlock: Drawn by me in Piskel, https://www.piskelapp.com
- Seashell sprites: itch.io, https://northshore.itch.io/free-16x16-pixel-seashells
- Font: Arimo on Google Fonts, https://fonts.google.com/specimen/Arimo