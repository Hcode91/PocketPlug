package com.hcode91.pocketplug

/**
 * The games inside the multi-game units, as their own menus list them
 * (read off the menus in the emulator). Lines starting "# " are menu sections.
 */
object GameLists {
    class Entry(val games: List<String>, val note: String, val numbered: Boolean = true)

    private val cache = HashMap<String, Entry?>()

    fun forMachine(id: String): Entry? = cache.getOrPut(id) { build(id) }

    private fun build(id: String): Entry? = when (id) {
        "ablmini" -> Entry(lines("""
Desert Strom
F22
Little Blackmask
Galaxy Killer
Five Kids
Super Fight1
Highway Racing
Overspeed Racing
Tank
Square
Boxes World
Table Tennis
Shooting Ballons
Diamond
Archer
Baseball
Xmas Gift
Trooper
Water Fire
Cat vs Dog
Pop Monster
Fireman
Stub Game
Danger Zone
Final Man
Corridor
Papa Zuma
Hot Speed
Soybeanstory
Magical Kitchen
Access Block
Germ Killer
Under Water Rescue
Heli Mission
Maze Puzzle
Battlefield
Monster War
Apple Chess
Dodgeball
HQ Fighter
Car Park
ET
Fishing Super
Magic Doors
Mars Worm
Master Chess
Maze Treasure
Connect Pipe
Super Tank
UFO Capture
Horrible Area
Warship
Hitting Mice
Snakes
Lawn Mower
Beetle
Plush Dog
Sea Man
Sur LC
Shoot
Radish Field
Chain Star
Undersea
Play Dice
Hurry
Orchard
Attacking
Volleyball
M Day
Dig Mines
Five Days
Robot
Airialhero
Starattack
Discus
2D Escape
Explorer
Clever Way
Ocean Prospect
Super Ward
"""), "")
        "88in1joy" -> Entry(lines("""
Fighter
Space War
Racing Car
Air Tiger
Pocky
Maze Ball
Magic Block
Street War
Hellfire
100 Meter Dash
Panzer Fly Car
Football
Winter Cup
Bumping R-16
Javelin Throw
Night Arrow
Van-1
Panda
Bicycle Race
High Jump
Scoring
Dragon
Long Jump
W W F L
Earth Guard
Ladangel
Hassle
Goodhand
Destroy1
Toto
Billiard
Combata
Super Bowl
110-M Hurdles
Beat Balloon
Cryptcar
Golgotha
Penguin
Roge Brer
Sky-Invader
Surface Fire
TNT
Smart Acel
Archery
Brush Roll 2
Aether Kavass
Bandits
Bounce
Conte Enegy
UFO Race
Mars-Man
Risker
Mars Climber
X Terk-2
Skeet Shooting
Gun Fight
Space War
Future Tank
Hoodle
Aether
Door Door
Bomb
Flying Bomber
Genius Chess
Triple Jump
Conqueror
Dada
Golfer
Mars
Maze
Rescue Kuck
Coin Tetris
UU Weapon
Gear Master
Astro Final
Monster
Shooter
Space 2050
Tennis
Spar
"""), "The menu lists 80 games (the box says 88).")
        "ablwikid" -> Entry(lines("""
Space War
High Tide
Hurricane
Air Force
Alien Attack
Frontier Fire
Bee's Attack
Shark
Ski
Road Hero
Future Soldier
Rescue
99 Layers
Balloon War
"""), "")
        "168pcase" -> Entry(lines("""
Contra
Panda Adventure
Tetris
Wizzy
Aether
Aether Kavass
Aimless
Radish Field
Angel
Antarctic Adventure
Arabian
Archery
Arena
Beankids
Enchanter
Bandits
Battle City
Battle City2
Billiard
Gold Digger
Bird Week
Bitha
Black White Chess
Bomb
Bomber Man
Bomb Sweeper
Bounce
Brush Roller
Bubble
Snow Field
Bug's War
Burbles
Burger Time
Burrow Explorer
Chack'n Pop
Circus Charlie
City Connection
Man in Red
Cobra of Sky
Cute Fish
Dada
Defender2
Deflower
Depth Bomb
Jungle Contra
Radar Bus
Devil Rider
Mine
Diamond
Dig Dug
Dinosaur
Discus Put
Care Bear
Fruitdish
110M Hurdles
Hangar
Bomb King
Awful Rushing
Dune War
Eggs
Goal Keeper
Excitebike
Exerion
High Jump
Combat
Fighter
Loop Gun
Lock On
Rope Games
Fire Base
Fish War
Formation Z
Front Line
Galaga
Galaxian
Gallagant
Gomoku
Hallihoo
Hit Mouse
Hoodle
Energy Zone
Unite War
Hot Speed
100M Dush
Ikki
IQ Champion
Javelin
Joust
Stub Game
Levin Action
Shot Put
Lode Runner
Lode Runner2
Shot Gun
Lunar Ball
Macross
Mad Xmas
Magic Bubble
First Defender
Mappy
Pobble
Mars
Conte Enegy
Combata
Maze Maid
Base1 Contra
Allied Forces
Cross Fire
Millipede
Move Box
Nibbles
Night Arrow
Ninja Kun
Final Man
Othello
Conqueror
Penguin
Penta Base
Poker
Pooyan
Shoot
Puzzle
Pyramid
Aether Fighter
Rescue Kuck
Risker
Road Fighter
Robot
Waterfall
Field Combat
Circus Vemture
Shrew Mouse
Rudder
Santa Claus
Sea War
Silent Hunter
Sky Destroyer
Sky Invader
Freecell
Triple Jump
Space ET
Space War
Spar
Star Force
Star Gate
Surface Fire
Base2 Contra
Brush 2
Tactful Mokey
Tank A1990
Tennis
The Archer
Tip Moto
TNT
Twin Cards
Twin Copters
Twin Fish
UFO Race
Undersea Arena
Long Jump
Warpman
Warrior
Wrestle
X Racing
Yie Ar Kung Fu
Zippy Race
Alien's Lair
Clown
"""), "")
        "36pcase" -> Entry(lines("""
Super Contra
Super Mario Brothers
Tetrisa
Boom Man
Balloon Fight
Donkey Kong
Excitebike
Galaga
Spartan X
Arkanoid
Five Chess
Mahjang
Ice Climber
Pac Man
Mario Bros
Tennis
Circus
Pooyan
Battle City
F1 Race
Pin Ball
Soccer
Lode Runner
Nuts Milk
Olympic
1942
Macross
Star Force
Road Fighter
Badmiton
Sky Destroyer
Bomb Jack
Chinese Chess
Urban Champion
Mappy
Penguin Kun Wars
"""), "")
        "500in1hh" -> Entry(lines("""
Chitei Tanken
Angry Bird
Contra1
Super Contra 2
Jackal
Rush'n Attack
Mitsume ga Tooru
Snow Bros
Contra Force
Super Contra 6
Super Contra 7
Super Contra 8
Final Mission
Super Mario Bros
Super Mario Bros3
Super Mario 6
Super Mario 9
Super Mario 10
Super Mario 14
Super Mario 16
Dr Mario
Street Fighter 20
Kick Master
Mighty Final Figh
Street Fighter VI
Mortal Combat 4
Adventure Island
Adventure Island2
Adventure Island3
Gradius
Life Force
Ninja Turtles 1
Chip & Dale 1
Chip & Dale 2
Chip & Dale 3
Hot Blood Basketb
Hot Blood Story
Hot Blood High Sc
Double Dragon 1
Double Dragon 2
Double Dragon 3
Double Dragon 4
Tiny Toon Adventu
Ninja Gaidem 1
Goonies
Battle City
Tank A 1990
Tetris
Chinese Chess
Gomoku Narabe
Mahjong 2P
Mahjong 4P
Yie Ar Kung-Fu
Spartan X
1942
Macross
Circus Charlie
Bomber Man
Lode Runner
Lode Runner 2
Ice Climber
Donkey Kong
Donkey Kong Jr
Donkey Kong 3
Arkanoid
100M Dush
10-Yard Fight
110M Hurdles
Addition
Aether2
Aimless
Airial Hero
Air Umbrella
Angel
Angler Fish
Antarctic Adventu
Antiquarium
Toy Story
Super Arabian
Lido
Archery
Arena
Assart
Awful Rushing
Baccarat
Balloon Fight
Base Ball
Dragon
Bean Kids
Violent
Binary Land
Bird Week
Bitha
Black White Chess
UFO Race
Bomb
Bomb King
Bomb Sweeper
Bounce
Box World
Brush Roller
Bubble
Bugbear
Bug's War
Burbles
Burger Time
Burrow Explorer
Cannonade
Care Bear
Chack'n Pop
City Connection
Pac Pac Land
Close Quarters
Clu Clu Land
Coast Guard
Cobra of Sky
Gold Digger
Combata
Conqueror
Conte Enegy
Corridor
Crisis
Crypt Car
Crystals
Cub Adventure
Cute Fish
Dada
Defender 2
Defensive
Deflower
Denger Zone
Depth Bomb
Devildom Doom
Devil Rider
Devil World
Diamond
Diamonds
Dice
Dig Dug
Small Dinosaur
Discus Put
Dominoes
Donkey Kong Jr Math
Door Door
Dragon Den
Dune War
Eggs
Billiard
Enchanter
Excitebike
Exerion
F1 Race
Slalom
Field Combat
Airway
Final Man
Firebase
First Defender
Destroy I
Fish War
Five Days
Formation Z
Frantic Mouse
Freecell
Front Line
Fruit
Fruit Dish
Future Tank
Galaga
Galaxian
Gallagant
Garden War
Gate
Ghost Palace
Ghost Ship
Glommy Chess
Goal Keeper
Goblet Tower
Golf
Golfer
Grot Kid
Hallihoo
Pocky
Hexapod War
High Jump
Memory Test
Hit Mouse
Hoodle
Hot Speed
Hyper Olympic
Hyper Sports
Ikki
Inkfish
IQ Champion
Javelin
Jewelry
Joust
Jumping Kid
Jungly Guy
Karateka
Elevator Action
Space Invaders
Levin Action
Link
Jump Long
Lucky Time
Lunar Ball
Lunarian
Lunation
Mad Xmas
Magic Bubble
Magic Place
Man in Red
Mappy
Mario Bros
Mars
Mars Man
Maze
Maze Maid
Millipede
Miner
Motoboat
Move Box
Nibbles
Night Arrow
Ninja Kun
Numbers
Nuts Milk
Old Maid
Muscle
Pac-Man
Paigow
Panzer Attack
Pathway
Dream Way
Penguin
Penta Base
Pillar
Pinball
Plush Dog
Pobble
Poker
Polar Bat
Pooyan
Popeye
Word Puzzle
Puzzle
Pyramid
Radish Field
Raid on Bungelin
Rescue Kuck
Resistant
Risker
Road Fighter
Robot
Roge Brer
Rudder
Rural Goblin
Salver
Santa Claus
Scuba Hunt
Season Garden
Sea War
Shoot
Shot Put
Shrew Mouse
Sky Destroyer
Sky Invader
Small Mario
Snowball
Space ET
Space War
Spar
Star
Star Fighter
Star Force
Star Gate
Strafe
Stub Game
Surface Fire
Tactful
Tactful Mokey
Tennis
The Archer
The Farmer
TNT
Transmission
Triple Jump
Twin Boar
Twin Cards
Twin Copters
Twin Fish
Undersea Arena
Urban Champion
Warpman
Warrior
Way Out
Wrestle
X Racing
Zippy Race
"""), "The menu counts to 500: entries 301-500 repeat entries 101-300.")
        "240in1ar" -> Entry(lines("""
# Sports
VR Tennis
Penalty Shootout
Worldwide Top Scorer
Football Training
Table Soccer
Beat Brick
Goals
6-A-side Football
Header
Soccer Cup Final
Badminton
Ski
Basketball
Darts
Ice Hockey
Shadowbox
Hercules
Soccer Boy
Skateboard
Horse Race
Roads
Cricket
Golfer
Rugby Fight
Animal Tennis
Wrestling
Drift Racing
Motorcycles
Motor Racer
Dodge the Ball
Super Bowling
F1 Race
Autoboat Contest
Table Ball
Baseball
Shoot
Shotput
Discus
Goalkeeper
# Shooting
Galaga
Street Man
Super Shooter
Missiles
Duck Hunter
Penguins
Sky Fighter
Wave Tiger
Popo
Tiger Man
UFO
Water Fire
Spacewar
Bug Fight
Shelters
Tanks
Magmax
Space Fighter
Fighter Plane
Enemy Attacker
Ship Defender
Seicross
Radar
Air Buster
Maze Arrow
Troopers
Bomb Release
Earth Defender
Trek
Sky Walker
Air Socker
Star Soldier
Battle Field
Battle Field 2
Galaxy War
Sea Fighter
Space War 2
Galaxy War 2
Shuttle Attack
Defender
Mighty Boys
Enemy Hunt
Tank
Trooper
Shooting Ballons
Robot
Final Man
Archer
Close Quarters
Enchanter
Defensive
Dragon Den
Airial Hero
Ghost Palace
Final Fighter
# Puzzle
Sudoku
Unwonted
Gem Copy
Fruit Couping
Rabbit
Pipes
Crazy Coins
Copy It
Twin Cards
Find Different
Western Restaurant
Germ Killer
Painting
Route
Match Up
Math Genius
Harry
Carpark
Picture Matcher
Picture Magic
Push Box
Ball Switch
Zoology
Magic Ball
Photo Puzzle
Maze
Speed Type
Stainless Glass
Ball Eliminator
Lets Count
Loop Legend
Tent
Bead Switch
Lode Runner
Math Genius
Match Up
Number Puzzle
Bead
Pyramid
Secret Mission
Fling Ball
Sum It Up
Pattern Puzzle
Box Jump
Color Balls
Constellation
Fire
Tryst
Genius
Gluttonous Snake
Smart Girl
Pillar Break
Lucky Ball
Dice
Backgammon
Maze Link
Balloon Chess
Cards
Chess
Convection
Battlefield
Toy Factory
Horrible Area
Lawn Purge
Undersea
Burrow
Panda
Tactful
Gem
# Arcade
Whack Mole
Music Composer
Blue Jack
Shepherd
Dual Hoopers
China Corpse
Fatso Jumper
Cat vs Dog
Magical Kitchen
Build Man
Duel
Helli Mission
Squirrel Courtship
Maggie
Iceberg
Farm Keeper
Cross River
Terminal
Fruit Eater
Exit
Fruit Collector
Abscondee
Smart Bomber
Gluttonous Dog
Jump Mouse
Maze Bomber
Car Treasure
Wall Breaker
Worms
BeeSting
Jungle Max 1
Birds
Survival
Combat Cars
Balloon Warrior
Balloon Zone
Wing Fighter
Falling
Maze Adventure
Street War
Sword Combat
Rescue the Girl
Tele Port
Gold Finder
Pro Sweeper
Ghost Adventure
Underground Battle
Candy Eater
Rabbit Girl
Wrecking
Acrobatics
Arabian
Robbers
Diamonds
Train Saver
Bonaza Bounce
Bee Jumper
Ice Climb
Key Finder
Ninja Stars
Climb Up
Ninjas
Underground
Maze Tpooper
Boat Race
Sqoon
Exist
Brave Boy
Cute Fish
Diamond
Plush
Blobman
Penguin
Eating
Fireman
Hit Mouse
Rocketman
"""), "")
        "265games" -> Entry(lines("""
# Main menu
Goal Keeper
Basketball
X-Racer III
Sky Hawk
Bubble
# Racing
Final Race
Motor Race
Thunder Race
Speed Motorboat
Malibu
Speed Race
Boat Race
Dash Motor
Super Skiing
Super Motor
Super F1 Race
Fish Journey
Deformable Car
Lightning
Racing Car
# IQ
Puzzle
Switchman
Grass Cutter
Snake
Bomb Kid
Tower Ladder
Railway Builder
Pipe Worker
Number Memory
Photo Match
Sky Up
Magic Key
Cross Street
Mine
# Sport
Bowling
Soccer Training
Shooting
Dart
Ring Game
Super Fishing
Soccer
Balance Walk
Hula Hoop
Curling
Archery
High Jump
Long Jump
Triple Jump
# Action
Heroic Pilot
Undersea War
Tank Tank
Space Defence
Base Defense
Horrific Collapsar
Space Warrior
Super Archer
Battle Tank
Earth Defence
Helicopter
Space Attack
Space Defend
The Last Fortress
# Adventure
Adventurer
Night Shooter
Riding Hunt
Hunting
Street Shooting
Brave Boy
Battleship
Beach War
Trooper
Final Blood
Cat's Guide
U Force
Kid Adventure
Bailout Blocks
"""), "The menu holds 76 games (the box counts 265): five on the main carousel, the rest in the 5 Game Zones.")
        "a6plus" -> Entry(lines("""
1942
3 Eye
Adventure Island 1
Adventure Island 2
Adventure Island 3
Adventure Island 4
Angry Bird 2
Angry Bird 3
Double Dragon 1
Double Dragon 2
Double Dragon 3
Double Dragon 4
Banana Prince
Batman
Battle City
Battle Formula
Battle Tank
Beach Volleyball
Billiard
Blue Shadow
Contra Force
Probotector II
RAF World J
Super Contra 1 12in1
Super Contra 2
Super Contra 2 20in1
Super Contra 2 24in1
Super Contra 6
Super Contra 7
Super Contra 8
Super Contra J
Tank H 1990
Boy Soccr
Bomber Man
Bubble Bobble Park 2
Macross
Circus Charlie
Dead Fox
F-1 Race
FC Genjin J
Galaga
Galaga Plus
Galaxian
Chip'n Dale 1
Chip'n Dale 2
Gold Digger
Golden Axe IV
Kagerou Densetsu J
Gradius
Greeds
Parodius
Gyrodine
Karateka
Hiryuu no Ken 3 J
Juuouki J
Kick Master
Legend of Kage
Lode Runner
Lode Runner 2
Metal Max J
Mickey Mouse
Mickey Mouse III J
Mickeys Safari in Num
Mighty Final Fight
Road Fighter
Mortal Kombat 4
Nekketsu Crashboy
Nekketsu Ice Hockey
Nekketsu Jidaigeki
Nekketsu Kakutou Dens
Nekketsu Koushinkyoku
Nekketsu Monogatari J
Nekketsu Soccer J
Nekketsu Street Baske
Ninja Gaiden 1
Ninja Gaiden 2
Ninja Gaiden 3
Ninja Turtles 1
Ninja Turtles 2
Ninja Turtles 3
Megaman III
Megaman V
Plants vs Zomb
Street Fighter 12
Street Fighter 2010
Side Pocket J
Snow Bros
Tank A 1990
Spartan X
Spartan X 2 J
Spider-Man
Spiderman 2
Spiderman 3
Super Chinese
Super Chinese 2
Super Shinobi
Tiny Toon 3
Tiny Toon Adv.
Tiny Toon Adv. 2
Viper
Yie Ar Kung-Fu
Warehouse Boy
100M Dush
110M Hurdles
Caveman Game
10-Yard Fight
1999 J
Chipmunks II
4 Mahjong
8 Eyes
80 Days
Abarenbou Tengu
Aces Iron Eagle III
Adventure of Rocky
Adventurer
Adventures of Lolo
Adventures of Lolo 2
Aerial Hero
Aerial Warfare
Aether
Aether Fighter
Aether Kavass
Aether Mission
Afro Man
Aim Cruise
Dora Bros
Air Alert 1
Air Raider
Air Umbrella
Air Wolf
Airial Hero
Airway
Akuma no Shoutaijou J
Aladdin
Aladdin III
Alice Cooper
Alien 3
Alienis
Altered Beast
Dracula
Animal Blockes
Antarctic Adventure
Arabian
Arena
Ares
Argus
Arkanoid
Asmik Kun Land J
Assart
Astro Fang
Astyanax
Atlantic Fishing
Babel no Tou
Baccarat
Backgammon
Backstroke
Dragon
Badminton
Bakushou Ai no Gekijo
Dorae Bomb
Baltron
Bananan Ouji no Daibo
Bandits
Barbie
Bart vs the Space Mut
Bart vs. the World
Bartman
Base Wars
Baseball Fighter
Baseball Stars
Baseball Stars II
Bases Loaded 3
Bases Loaded 4
Basketball
Batman Flash
Battle Beasts
Battle Field
Bean Kids
Bear vs Thief
Bicycle
Binary Land
Bionic Tank
Bird Week
Bitha
Black White Chess
Blackjack
Blaster
Blaster Master
Blink Ultra Hard
Blink3
Blob Buster
Blob Muncher
Block Puzzle
Blodia Land
Blue Marlin
Boat Race 2
Bokosuka Wars
Bolt Action
Bomb
Bomb Sweeper
Bonk's Adventure
Booger Man
Boomman
Bounce
Boxing Wrestle
Brave Boy
Break Man III
Breast Stroke
Brush Roller
Bubbles Puzzle
Bucky O'Hare
Bug
Bugbear
Burai Fighter
Burger Time
Burrow Explorer
Butterfly Stroke
B-Wings
Calculate
Calculator
Candy Workshop
Cannonade
Capcom Barcelona92
Caper Alone
Captain America
Captain Planet
Captain Tsubasa Vol 2
Cardg
Care Bear
Castle Quest J
Castle Vania II
Caveman Ninja
Chack'n Pop
Challenger
Chase H.Q.
Checkers
Chef Adventure
Chess
Chexdes
Chiki Chiki Machine M
Chronicle of the Radi
Chu Da D
Chubby Cherub
Circle Racing
City Connection
Cliff Hanger
Close Quarters
Clown's Mission
Clzlcn
Cobra of Sky
Colcotha
Colliding
Columbus J
Combata
Conqueror
Conquest of the Cryst
Conte Enegy
Contest 2004
Convection
Corridor
Cowboy Kid
Crazy Eights
Cricket
Cross Fire
Crypt Car
Cute Fish
Cyber Ball
Dada
Daiku no Gen San J
Dangerbridge
Dark Castle
Darkwing Duck
Defender II
Defenders of Dynatron
Deflower
Demogorgon Monk
Depth Bomb
Darkman
Destroy I
Destructive Dan 3
Devil Rider
Dough Boy
Difference
Dig Dug
Dig Dug II
Ding Dong
Discus Put
DJBoy
Dominoes
Donald Magic
Dirty Harry
Dragon Spirit
Dragon Strike
Dragons Lair
Dream Master
Duck
Duck-II
Days of Thunder
Earth Worm Jim 3
Eating
Egg Contest
Eidolon's Revenge
Eigo Asobi J
Elevator Action
Empire Strikes Back
English
Eon Man
Escape from Base 57
Escapeway
Europesensen
Dragon Den
Kachiuma Densetsu J
Exed Exes
Exerion
Exist
Explorer
Extreme Rally
F1 Circus
F-1 Hero 2 J
F-1 Hero J
F-1 Sensation
F-117A
F-15 Strike Eagle
F22
Falling Fruit
Family Boxing J
Family Circuit J
Family Jockey J
Family Mahjong J
Family Mahjong2 J
Family Pinball J
Family Stadium87
Family Tennis J
Famista'89 Kaimaku Ba
Fantasy Zone
Fatal Fury Special
Felix the Cat
Felix the Cat 2
Field Combat
FIFA 2002
FIFA 2004
FIFA 2005
FIFA-96 J
FIFA-99
Fighter
Fighting Road J
Final Fighter
Final Mission
Finaly Land
Fire Bird
Fire Bird J
Fire Dragon
Fire'n Ice
Fish War
Fishing
Fishwar
Kage
Flappy
Flappy Jack
Flipull
Forest Kid
Formation Z
Frantic Fishing
Free Style
Freecell
Front Line
Frontline Gallop
Fruit Gift
Fuel
Future Tank
Fuzzical Fighter
Galaxy 5000
Galaxy Patrol
Galg
Gargoyle's Quest II
Gate
Gauntlet
Gauntlet2
Geimos
Gemgame
Genpei Toumaden J
Ghost Palace
Ghost Ship
Giabbit
Gin Rummy
Glommy Chess
Goal-3
Gobang
Goblet Tower
Gofish
Gold Medal Challenge
Golgo13
Gun-Dec
Goonies
Gradirs
Grand Startegy
Grot Kid
Guerilla War
Gulf War
Gun Nac
Gundam J
Gundec J
Hacker
Karnov J
Happy Birthday Bugs
Happy Match
Harry Potter
Hassle
Heavy Barrel
Helicopter
Hell
Hello Kitty
Hen Sons
Hexa
Hexapod
Hexapod War
High Card
High Jump
Highway Racing I
George Foreman's KO B
Hissatsu Shigoto Nin
Hitting Mices
Home Alone 1
Home Alone 2
Hoodle
Hook
Huarongdao2
Hunt for Red October
Hydlide
Hyper Olympic
Hyper Sports
Mahjong Taisen
Mahjong3
Igo Meikan
Igo Shinan
Ikki
Image Fight
Indiana Jones
IQ Champion
Irontank
Isolated Warrior
J League Fighting Soc
J League Winning Goal
Jack Chan J
James Bond Jr
Javelin Throw
Jewelry
Jeweltetris
Joe Mac
Joust
Joy Mecha Fight J
Jumping Kid 2
Jumpin'Kid J
Jump-Jump
Jungle Book
Jurassic Boy
Jurassic Park
Jurassic Park the Los
Kabuki
Kabuki J
Kawa no Nushi Tsuri J
Kero Kero Keroppi
Kero Kero Keroppi 2
Kero Kero Keroppi 2 J
Kicking Now
Kickle Cubicle
Kid Klown
King's Quest V
Kinnikuman J
Maluex J
Kiwi Kraze
Klax
Knight Rider
Knock Time
Krusty's Fun House
Kun Land
Mappy
Kyatto Ninden Teyande
Kyouryuu Sentai Juura
Kyuutiger J
Ladangel
Lair's Secret
Lan Master
Last Action Hero
Lattice Winner
Lawn Purge
Le Comte de Monte Cri
Legacy of the Wizard
Levin Action
Little Krishna
Little Magic J
Little Ninja Brothers
Little Samson
Live in Power Bowl J
Lone Ranger
Long Jump
Lot Lot
Lowgman
Lucky Ball
Lucky Time
Luigi and Christmas Q
Luigi and New Quest
Lunar Pool
Lunarian
Lupin Sansei
Mappy-Land
Poker
Machine Mou Race
Chou Jikuu Yousai J
Mad Max
Mad Xmas
Mafat Conspiracy
Magic Aldoropie J
Magic Block
Magic Candle J
Magic Jony
Magician
Magmax
Poker AV
Mahjong Clear
Polar Bat
Polk
Pong
Mars
Mars Man
Masked Man
Matendouji
Maze
Mazemaid
MC Kids
Mickey in Letterland
Mendel Palace
Metro Cross
Metro Mania
Michael Andretti's Wo
Might and Magic
Mighty Final Fight J
Millipede
Miner 1
Mission Impossible
Mo Dao Shi Yin Mou
Monkey King
Monster in My Pocket
Moon Crystal
Move Box
Ms. Pac-Man
Murder Club
Muscle
Mystery J
Nadia
Naitou J
Namco Tennis 86 J
Namco Tennis 87 J
Namco Tennis 88 J
Nascah Challenge
Nekketsu Crashboy J
Nekketsu Ice Hockey J
Nekketsu Jidaigeki J
Nekketsu Kakutou Dens
Infiltrator
Nekketsu Soccer Leagu
Nekketsu Street Baske
Nemo Pajama Hero
Newzealand Story
Night Arrow
Night Shade
Ninja Fighter
Ninja Hanam
Ninja Hattori Kun
Ninja Kun
Ninja Ryukenden 2 J
Ninja Ryukenden 3 J
Noahs Ark
North South
Novice
Nuts Milk
Nyankies J
Obake no Q Tarou J
Old Maid
One by One
Onyanko Town J
Optimus Minor
Orchard Kavass
Othello
Othello 2
Over Horizon
Overlord
P.O.W Prisoners of Wa
Pac Man
Pac Man III
Pac Pac Land
Pachi Com
Pachiokun 3
Pachiokun 5
Pachislot Adventure 2
Pac-Land
Pac-Mania
Pai Gow Poker
Pooyan
Panic Restaurant
Panzer Fly Car
Paper Boy
Para Shooter
Parallel World
Parasol Henbee J
Pathway
Penguin Kun Wars
Penguin Seal
Pi Nuo Cao De Fu Su
Pikachu5
Strafe
Pindable
Pka Chu
Planet Race
Play Dice
Plumber
Porter
Portopia Renzoku
Power Blade
Power Blade II
Power Boat
Power Ranger J
Power Rangers 2 J
Power Soccer
Primitive Man
Primitive Woman
Project Doom
Protoman
Protoman5
Pro-Wrestling
Pulver
Punisher
Puzzle
Pyramid
Q Bert
Quarth
Quest Forge
Quest of Ki
Quinty
Racea Merica
Racing Fighter
Rackets Rivals
Street Fighter V 20P
Radia War
Radish Field
Raid on Bungeling Bay
Rainbow Silkroad
Rampage
Rampart
Ranch Boy
Rapid
Rasaarui Shii Quest J
RB Chess
RBI Baseball 1
RBI Baseball 2
RBI Baseball 3
Red Ariimaa II J
Ren Stimpy Show
Rescue Kuck
Rifle Range
Ring King
Risker
River City Ransom
River Jump
Road Worker
Robocco Wars J
Robocop
Robocop vs the Termin
Robocop2
Robocop4
Robot
Robot 2
Robot Block
Robot Gyro
Robot Maze
Rock'n'Ball
Rockin' Kats
Rockman 3 J
Rockman 5 J
Rockman X
Rocky and Bullwinkle
Roge Brer
Rollerblade Racer
Rollergames
Rolling Thunder
Roundball Challenge
Route16 Turbo
Rumble and Frenzy
Rush-up Boxing
Saint Seiya V
Sand Shot
Sanma no Mei Tantei J
Sansaara Naaga J
Sansuu Asobi J
Santa Claus
Sasa
Satsujin Club
Scoring
Scuba Hunt
SD Hero J
SD Sengoku Bushou Ret
Sea War
Seaman
Seaport Guarl
Secret Ties
Seething
Seicross
Seirei Densetsu Lickl
Shadow Gate
Shadow of the Ninja
Shadow Warriors II
Samurai
Shancara J
Shanghai Mahjong II J
Shatterhand
Shift
Shooting
Shootmath
Shot Put
Shounen Ashiba J
Shrew Mouse
Silent Hunter
Silk Worm
Silva Saga J
Skateboard Kid
Sky Destroyer
Sky Dreamer
Sky Invader
Sky Kid
Street Gangs
Slap Goblin
Slapjack
Slots
Smackdown
Small Dinosaur
Stub Game
Snaffo
Sniper
Snowball
Super Rescue J
Soda
Sodoku
Soldier
Solitaire 1
Solitaire 2
Solomon's no Kagi 2
Sonic
Sonson
Soreike! Anapanman J
Sky Wing
Space Invaders
Space War
Spades
Spar
Speed Challenge
Speed Racing
Spelunker
Splatter J
Spy vs Spy
Sqoon
Squeezer
Stanley
Star 1
Star 2
Star Force
Star Gate
Star Luster
Star Trek
Star Wars
Star Wars 2
Sub Attack
Sugoro Quest
Sugoro Quest J
Sui Tang
Summer Carnival 92
Sunman
Super Bowl
Super Fighter
Super Fighter 1
Super Hero
Target Practice
Teletubbies
The Flintstones 1
Tennis 2
Super Sprint
Super Spy Hunter
Super Tennis
Super Turrican
Super Xevious
Superman
Superstar Pro Wrestli
Surface Fire
Sword Master
Tactful Monkey
Tagteam Pro Wrestling
Taito Basketball
Talespin
Tank
Tennis Ball
Terminator
Terminator 2
Tetra Star
Tennis 3
Xia Ke Qing
Xmas Gift
Tetsuwan Atom
Texashold
The Archer
The Flintstones 2
The Farmer
The Last Ninja
The Legend of Khresna
Thexder
Three Country
Three Kingdom
Thrilla's Surfari
Thwaite
Tiger-He
Time Zone J
Tiny Toon Cartoon Wor
Titanic
TNT
Toad in the Hole
Todos Contra
Tom Sawyer no Bouken
Tom Jerry
Tom Jerry 3
Tomb Raider
Top Gun Dual Fighters
Topgun Second Mission
Totally Rad
Xmen2
Toxic Crusaders
Toy Bricks
Toy Factory
Toy Story
Trans-Mission
Triple Jump
Trolls in Crazyland
Trolls in Crazyland J
Trump Tank
Tunnel War
Tunny
Turtles Fighter
Turtles Fighter II
Turtles Fighter III
Twin Boar
Twin Cobra
Twin Copter
Twinbee
UFOracing
UFOuria
Ultimate Air Combat
Ultimate Basketball
Ultramanclub 2 J
Ultramanclub 3 J
Undersea
Uninvited
Upin Ipin Adventure
Chiteisenkuu J
US Championship V'Bal
Utmost Warfare
Utsurundesu J
UU Weapon
Valkyrie no Bouken J
Van 1
Vanguard
Video Player
Violent
Volguard II
Wacky Races
Wacky Races J
Wagan Land
Zen Intergalactic Nin
Wait and See
Wanpaku Kokkun J
War of Space
War Zone
Wario no Mori J
Zero Gravity
Warpman
Water Pipe
Wayne's World
Wayout
WCW Wrestling
Were Wolf
Western Kids J
Whale
Where's Waldo
Whomp Em
Widget
Wolverine
Wonder Ball
Wonder Rabbit
World Champ
Chiyo no Fuji J
World Cup 2002
World Cup Soccer
World Rally Champions
Worldcup
Castle Excellent
Wurm
X Racing
Xevious
YS2 Ancient YS Vanish
Yume Penguin Monogata
Zhan Guo Qun Xiong Zh
Zippy Race
WWF Steel Cage Challe
Zoids Mokushiroku J
Zombie Nation
Zoom
"""), "Names as the English menu shows them; \"J\" marks Japanese versions.")
        "afbm7800" -> Entry(lines("""
Adventure
Air Sea Battle
Asteroids
Battlezone
Breakout
Canyon Bomber
Centipede
Crystal Castles
Desert Falcon
Food Fight
Gravitar
Haunted House
Millipede
Planet Smashers
Saboteur
Sky Diver
Solaris
Sprintmaster
Warlords
Yars' Revenge
"""), "15 games first released on the 2600 and 5 on the 7800, ported to this console's NES-compatible chip.", numbered = false)
        "airblsjs" -> Entry(lines("""
Over the Cloud
Helicopter
Last Battle
Air Mission
F-15
"""), "")
        "abl4play" -> Entry(lines("""
Fortress Defender
Cannon Ball
Wizard Ball
Turn and Whack
Mountain Bike Rally
Soccer Maniac
Caterpillar
Christmas Surprise
Territory Pursuit
The Power Game
"""), "")
        "bl339" -> Entry(lines("""
DESERT
X PLAN
CONTRA 7
F22
SUPER FIGHTERS
INCLEMENT TRIP
BOLIDE
FIGHTER
JACKAL
RUSH N ATTACK
STARWARS
90 TANK
COMBAT
EXERION
FORMATION Z
GALAGA
GALAXIAN
MACROSS
SKY DESTROYER
SPACE ET
STAR FORCE
STAR GATE
1942
B WINGS
BALTRON
DESTROY
EXED EXES
GALG
GEIMOS
GYRODINE
SEICROSS
SQOON
THEXDER
ARGUS
TWIN BEE
STAR SOLDIER
ASO
ALIENIS
GRADIUS
SPY HUNTER
TIGER HELI
TRANSFORMERS
AIR ALERT
CANNONADE
CLOSE QUARTERS
FIREBASE
FIRST DEFENDER
FIVE DAYS
GALLAGANT
PANZER ATTACK
POBBLE
STAR FIGHTER
STRAFE
AETHER CRUISER
AIM CRUISE
PULVERATION
SEAPORT GUARL
SEAWOLF
SUBMARINE
UTMOST WARFARE
VIGILANT
WAR ZONE
ORCHARD
TROOPER
STAR FIGHTER
STRAFE
AETHER CRUISER
AIMCRUISE
SHEER NIJIA3
OVERLOAD
BERSERKER
ELF LEGEND
DOTEY CAT
ENCHANTER KUE
MITSUME
HAPPY ANGEL
PANDA
JOY ANIMAL
ROGE BRER
ADVENTURE MURIO
HELLFIRE
SPIDER MAN
KAGE LEGEND
ALADDIN 3
ARABIAN
BOMB SWEEPER
CIRCUS CHARLIE
BANDITS
JOUST
NINJA 1
NINJA 2
URBAN CHAMPION
ASTRO ROBO SASA
BOKOSUKA WARS
CHUBBY CHERUB
DRUAGA
MAGMAX
PIKA CHU
NINJA 3
QBAKE
SONSON
SPELUNKER
STAR LUSTER
VOLGUARD II
CHALLENG
GOONIES
SUPER CHINESE
FRIDAY THE 13
LITTLE HAG
DUNE WAR
FRANTIC MOUSE
FRUIT DISH
LUNARIAN
POLAR BAT
ROBOT
ABSCONDEE
FATED PIRATE
FINAL BLOOD
FOREST ADVEN
GHOST CASTLE
ISLAND
LITTLE WITCH
MAN IN RED
NUT CRACKY
POWER ROBOT
SPIDERMAN 2
SPIDERMAN 1
THROUGHMAN
LADANGEL
FISHWAR
ABSCONDEE
FINALDUEL
HOKUTO NO KEN
AIMLESS
SUPER BOY
10 YARD FIGHT
BASE BALL
EXCITE BIKE
F1 RACE
GOLFER
HYPER OLYMPIC
HYPER SPORTS
KARATEKA
LUNAR BALL
ROAD FIGHTER
HOODLE
TENNIS
YIE AR KUNG FU
ZIPPY RACE
BADMINGTON
ICE HOCKEY
ONYANKO TOWN
PRO WRESTLING
VIOLENT
SOCCER
SPARTAN X
VOLLEY BALL
BOL TACTION
TRACK FIELD
BOWLING
POWER SOCCER
BOXING WRESTLE
ARENA
AWFUL RUSHING
BASEBALL NEW
THE ARCHER
ANIMAL CONTEST
DEFORMABLE
FLING BALL
JUMP JUMP
JUMPING KID
LIGHTNING
PONGPONG
LUNATION
SHOT PUT
THE ARCHER
ANIMAL CONTEST
DEFORMABLE
ANTI SARS
ANTARCTIC ADVEN
BALLOON FIGHT
BINARY LAND
BIRD WEEK
BOMBER MAN
BRUSH ROLLER
BURGER TIME
CHACK AND POP
CHESS
DEFLOWER
DEFENDER
DIG DUG 1
CONTE ENEGY
RESCUE KUCK
TACTFVL MONKEY
DOOR DOOR
FRONT LINE
RAID BUNGELING
ICE CLIMBER
LODE RUNNER
MAGIC JEWELRY
MAHJONG 4P
MAHJONG 2P
MAPPY
MILK N NUTS
MILLIPEDE
MUSICE
NAITOU
PINBALL
OTHELLO
MAZE
BITHA
DADA
WARPMAN
WAREHOUSE BOY
ARKANOID
BOMB JACK
PORTER
DIG DUG 2
DRAGON
DUCK
ELEVATOR ACTION
FLAPPY
FRUIT PIG
HEXA
LOT LOT
PAC LAND
PACHI COM
PYRAMID
ROUTE 16
SPY VS SPY
TETRIS 2
WARS
XEVIOUS
CHINESE CHESS
FLIPULL
QUARTH
SOLOMON
WISDOM
MOAI KUN
ANGRY BIRD
AQUARIUM
BURBLES
BURROW EXPLORER
BUGS WAR
BOMB KING
BUBBLE
COAST GUARD
CUB ADVENTURE
DEPTH BOMB
DIAMOND
GARDEN WAR
GATE
HALLIHOO
HEXAPOD NEW
HEXAPOD WAR
LABYRINTH
MAD XMAS
MOTOBOAT
PENTA BASE
SEASON GARDEN
SHREW MOUSE
SNOWBALL
SMALL DINOSAUR
SILENT HUNTER
TWIN CARDS
UNDERSEA ARENA
BLOCKS WORLD
BUG CATCHER
BUSY BAR
CANDY WORKSHOP
CONTEST
COOKIES LABYRIN
CRYSTAL BLAST
DEJECTILE
EGG CONTEST
ESCAPEWAY
FAIRS TREASURE
FALLING BLOCKS
FISH STORY
FRUIT GIFT
GOLDEN BIRD
GREEDS
HAMMER N NAIL
HAPPY MATCH
ICE OCEAN
IQ CHAMPION
MAGIC EGG
MECCANO
MIRROE
MOUSE SNARE
MOUSE HERO
MOWING
CRYSTAL BALL
POLICE DOG LASY
POLICE VS THIEF
RABBIT VILLAGE
RIVER JUMP
DRINGLE
SPRING WORLD
STAR
TOY FACTORY
WATER PIPE
WILD WORM
WONDER BALL
SEAMAID
STRONG PILL
APPLE CHESS
PUZZLE
MOVE BOX
GOBLET TOWER
SNOWBALL
SMALL DINOSAUR
SILENT HUNTER
TWIN CARDS
UNDERSEA ARENA
BLOCKS WORLD
BUG CATCHER
BUSY BAR
CANDY WORKSHOP
CONTEST
COOKIE LABYRIN
CRYSTAL BLAST
DEJIECTILE
EGG CONTEST
ESCAPEWAY
FAIRS TREASURE
FALLING BLOCKS
DEVIL WORLD
DOUGH BOY
ARKISTAS RING
KING KNIGHT
WISDOM BOY
NEW MAN
ALIEN ASYLUM
CASTLE EXCELLENT
DEVILDOM DOOM
RURALGOBLIN
WARRIOR
ANGRY BIRD
"""), "Shooting, action, fighting, sport, puzzle and roles, one after the other.")
        "bittboy" -> Entry(lines("""
ADVENTURE ISLAND 4
SUPER MARIO BROS 3
ABARENB
ADVENTURE ISLAND 2
ADVENTURE ISLAND 3
AIRWOLF
ALIEN 3
CROSS FIRE
ANGRY BIRD 2
ASTYANAX
BANANAN
BATMAN
BRUCE LEE 2
BUBBLE BOBBLE PART 2
CHIP DALE 1
CHIP DALE 2
CHIP DALE 3
CONQUESTOFTHE CRYSTAL PALACE
CONTRA 24IN 1
CONTRA FORCE
DARKWING DUCK
DEAD FOX
DOUBLE DRAGON
DOUBLE DRAGON 2
DOUBLE DRAGON 3
DOUBLE DRAGON 4
FINALMISSION
GUERILLA WAR
GULFWAR
GUN DEC
GUN NAC
HOT BASKETBALL
HOT HIGH SCHOOL
HOT ICE HOCKEY
HOT MARCH
HOT NEW RECORD
HOT SOCCER
HOT STORY
HOT VOLLEYBALL
HOT WRESTLE
8 EYES
INDIANA JONES
RING KING
JUNGLE BOOK
JUUOUKI
KAGE
BATTLE FORMULA
KICK MASTER
KYUUKYOKU TIGER
RAD RACER2
MARIO 10
MARIO 14
MIGHTY FINAL FIGHT
MITSUME GA TOORU
MONSTER IN MY POCKET
MORTAL KOMBAT I V
NEW ZEALAND STORY
CAVEMAN NINJA
NINJA GAIDEN 2
NINJA GAIDEN 3
PANIC RESTAURANT
PIKACHU
POCKET MONSTER
P O W
POWER BLADE
POWER RANGERS 2
CLIFFHANGER
ROBOCOP
ROBOCOP 2
MISSION IMPOSSIBLE
ROBOCOP 4
ROCKIN KATS
SUPER SPRINT
CYBERBALL
FANTASY ZONE
SHATTERHAND
SILK WORM
SNOW BROS
SPIDER MAN
STREET FIGHTER 2010
STREET FIGHTER V I 12P
SUMMER CARNIVAL 92
SUPER CONTRA
SUPER CONTRA 7
SUPER CONTRA 8
FIREN ICE
SUPER SPY HUNTER
SWORD MASTER
TAITO BASKETBALL
ROLLERGAMES
TWIN COBRA
TINY TOON 2
TINY TOON 3
TOM JERRY
FAMILY TENNIS
TURTLE 1
TURTLE FIGHTER
WARWOLF
WHOMP EM
WOLVERINE
1942
ABSCONDEE
ADVENTURE ISLAND
AETHER CRUISER
AIM CRUISE
AIR ALERT
ALADDIN 3
ANIMAL CONTEST
ARKANOID
ASTRO ROBO SASA
BADMINTON
BALTRON
BLOCKS WORLD
BOKOSUKA WARS
BUG CATCHER
BUSY BAR
B WINGS
CANDY WORKSHOP
CHINESE CHESS
CHUBBY CHERUB
CONTEST
COOKIES LABYRINTH
CRYSTAL BLAST
DEFORMABLE
DEJECTILE
DESTROYI
DIG DUG 2
DOUGH BOY
DRAGON
DR MARIO
DUCK
EGG CONTEST
ELEVATOR ACTION
ESCAPEWAY
EXED EXES
FAIRY'S TREASURE
FALLING BLOCKS
HYDLIDE
FINAL BLOOD
FLAPPY
GALG
GEIMOS
GOONIES
GRADIUS
GYRODINE
HARRY POTTER
ICE HOCKEY
CHALLENGER
KUNG FU
LOT LOT
MACH RIDER
MAGMAX
MIGHTY BOMB JACK
NINJA 2
OBAKE NO Q TAROU
ONYANKO TOWN
PIPE DREAM
PORTER
SOCCER
SPARTAN X
SUPER MARIO BROS
TETRIS 2
THE LEGEND OF KAGE
MOUSE SNARE
TWIN BEE
10YARD FIGHT
4MAHJONG
AIMLESS
ANTARCTIC ADVENTURE
AQUARIUM
ARABIAN
ARENA
AWFUL RUSHING
BALLOON FIGHT
BASEBALL
BATTLE CITY
BATTLE CITY 2
BINARY LAND
BIRD WEEK
BLACK WHITE CHESS
BILLIARD
BOMB
BOMBER MAN
BOMB SWEEPER
BOX WORLD
BRUSH ROLLER
BUBBLE
BUG'S WAR
BURBLES
BURGER TIME
BURROW EXPLORER
CANNONADE
CHACK'N POP
CIRCUS CHARLIE
CITY CONNECTION
CLU CLU LAND
COAST GUARD
CUB ADVENTURE
DEFENDER 2
DEFLOWER
DEPTH BOMB
DEVILDOM DOOM
DEVIL WORLD
DIAMOND
DIG DUG
DONKEY KONG
DONKEY KONG 3
DONKEY KONG JR
DONKEY KONG JR MATH
DOOR DOOR
DUNE WAR
EXCITEBIKE
EXERION
F 1 RACE
FIELD COMBAT
FIRE BASE
FIRST DEFENDER
FIVE DAYS
FORMATION Z
FRANTIC MOUSE
FRONT LINE
FRUITDISH
GALAGA
GALAXIAN
GALLAGANT
GARDEN WAR
GATE
GLOMMY CHESS
GOLF
GOMOKU
HALLIHOO
HEXAPOD
HEXAPOD WAR
HIT MOUSE
HYPER OLYMPIC
HYPER SPORTS
ICE CLIMBER
IKKI
JEWELRY
JOUST
KARATEKA
LABYRINTH
LEVIN ACTION
LODE RUNNER
LODE RUNNER 2
LUNAR BALL
LUNARIAN
MACROSS
MAD XMAS
MAHJONG
MAN IN RED
MAPPY
MARIO BROS
MILLIPEDE
MOTOBOAT
MOVE BOX
MUSCLE
NAITOU 9 DAN SHOUGI HIDEN
NIBBLES
NIGHT ARROW
NINJA KUN
NUTS MILK
OTHELLO
PAC MAN
PANZER ATTACK
PINBALL
POBBLE
POKER
POLAR BAT
POOYAN
POPEYE
PYRAMID
RAIDON BUNGELING BAY
ROAD FIGHTER
RURAL GOBLIN
SEASON GARDEN
SHREW MOUSE
SILENT HUNTER
SKY DESTROYER
SMALL DINOSAUR
SMALL MARIO
SNOWBALL
SPACE ET
STAR
STAR FIGHTER
STAR FORCE
STAR GATE
STRAFE
TANK A 1990
TENNIS
THE ARCHER
TWIN CARDS
UFO RACE
UNDERSEA ARENA
URBAN CHAMPION
WARPMAN
WARRIOR
WRESTLE
YIE AR KUNG FU
ZIPPY RACE
"""), "")
        "cybar120" -> Entry(lines("""
Motor Rally
Runner Car
Last Cabra
Aero Engine
Ocean Quest
Pinball Track
Spin Ball
Insect Chase
Birdie Nest
Bingo Zap
Bolt Fighter
Conquer South Pole
Excel Racing
Star Ally
Slot Machine
Valiant Rescue
Zero Tiger
Fire Fighter
Jumping Ball
Speedy Way-X
VR Racing
Big Racing
Ogreish Flower
Track And Field
Path Finder
Balloon Man
Bump Car
Challenge 100
Texas Hold'em
Crazy Hit
Delta Fighter
Dump Lorry Race
Elfland
Fancy Match
Fast Race
Fish Quiz
Gear Race
Gp Race
Happy Diamond
Hard Win
Lonely Island
Loop Tennis
Matching Tiles
Monkey N Fox
Move Fun
Mr.Onion
Pet Shop
Pool Pro
Push the Ball
Racing Boat
Right Spot
Road Bumper
Space Castle
The Night
Towers
Truck Race
Ultra Doggy
Under the Sea
DeliveryMan
Freak Number
Igloo Land
Worm Catch
Ball Clash
Awake Baby
Ball Mania
Basketball
Bean's Adventure
Block Flying
Bingo
Block Out
Bounce
BeatTheBird
Garden Maze
Transportation
Go Bang
Animal Pool
Flying
Magic Diamond
Bubble Blaster
Build up Road
Catch the Egg
Dangerous Zone
Dart Champion
Dragon Fire
Fish Catcher
Golden Arrow
Grass Cutter
Jewel Master
Paint Master
Push the Box
Road Star
Sea War
Sky Mission
Magic Bubble
Bubble Factory
Super Surfing
Lucky Lawn Mower
Rainbow
Risker
Submarine War
Tank
Star Fighter
Bugs
Rb Chess
Shrew Mouse
Transmission
Difference picture
Roulette
110m Hurdles
Backstroke
Discus Put
High Jump
Javelin
Triple Jump
Adventurer
Sky dreamer
Mouse Hero
Magic Place
Grot Kid
Moto Rushing
"""), "")
        "d9_500" -> Entry(lines("""
ADVENTURE ISLAND4
MEGA MAN3
ADVENTURE ISLAND2
ADVENTURE ISLAND3
BANANA PRINCE
CHIP DALE1
CONTRA
DOUBLE DRAGON2
DOUBLE DRAGON3
GUN NAC
NINJA GAIDEN2
SNOW BROS
SUPER CONTRA
SUPER CONTRA7
POCKET MONSTER
1942
ADVENTURE ISLAND
AETHER CRUISER
AIM CRUISE
ANGRY BIRD
ANIMAL CONTEST
ARKANOID
ASTRO ROBO SASA
BADMINTON
BALLOON SHOOT
BALTRON
BICYCLE RACE
BLOB BUSTER
BLOCKS WORLD
BOAT RACE
BOLT ACTION
BOMB
BOMB JACK
BOXES
BUG CATCHER
BUSY BAR
B WINGS
CALCULATOR
CANDY WORKSHOP
CHEXDES
CHUBBY CHERUB
COOKIES LABYRINTH
CRAZY EIGHTES
CRYSTAL BALL
CRYSTAL BLAST
DEFORMABLE
DIG DUG2
DOUGH BOY
DUCK
BUG
ELEVATOR ACTION
ESCAPEWAY
EXED EXES
FATED PIRATE
FEAR MASTER
FIRE DRAGON
FISH STORY
FLAPPY
FLING BALL
FOREST ADVENTURE
FRANTIC FISHING
GALG
GEIMOS
GO FISH
GOLDEN BIRD
GOODHAND
GRADIRS
GYRODINE
GYROMITE
HAMMER AND NAIL
HAPPY MATCH
HASSLE
HEXA
HIGHCARD
ICE HOCKEY
ISLAND
PINBALL II
LIGHTNING
LITTLE WITCH
LOT LOT
MACH RIDER
MAGIC EGG
MAGIC MATHE MATIC
MAGMAX
MECCANO
MIGHTY BOMB JACK
MIRROR DEVIL WORD
MOUSE HERO
MOWING
MUSIC MOMENT
NINJA2
NUT CRACKY
OBAKE NO Q TAROU
OCTOPUS
ONYANKO TOWN
PACHI COM
PAC LAND
PANZER FLY CAR
PENGUIN KUN WARS
PIZZA BOY
POLICE DOG LASY
POLICE VS THIEF
PONG PONG
PORTER
POWER ROBOT
PRO WRESTLING
PULVERATION
RABBIT VILLAGE
RIVER JUMP
ROUTE16 TURBO
SCORING
OVERLORD
SEICROSS
PANDA ADVENTURE
SLOTS
SOCCER
SOLDIER
SOLITAIRE
SON SON
SPADES
SPARTAN X
SPELUNKER
SPRING WORLD
SPY VS SPY
SQOON
SQUEE
STAR LUSTER
STRONG PJCC
SUBMARINE
SUDOKU
TAG TEAM WRESTLING
THE PENGUIN SEAL
THEXDER
TINY TOON
TOAD IN THE HOLE
TO TO
BATTLE BEASTS
TOY BRICKS
TOY FACTORY
TRUMP TANK
TUNNY
TWIN BEE
UTMOST WARFARE
UU WEAPON
VAN_1
VIGILANT
VIOLENT
VOLGUARD2
VOLLEY BALL
WATER PIPE
WILD WORM
WONDER BALL
WORLD CUP2000
SUPER CHINESE
WRESTLING
XEVIOUS
YS TANK1990
100M DUSH
10 YARD FIGHT
110M HURDLES
4 MAHJONG
ADDITION
AETHER
AETHER FIGHTER
AETHER KAVASS
AIMLESS
AIR ALERT
AIR UMBRELLA
ANGEL
ANTARCTIC ADVENTURE
ANTIQUARIUM
APPLE CHESS
AQUARIUM
ARABIAN
ARCHERY
ARENA
ASSART
AWFUL RUSHING
FALLING
BANDITS
FIRST DEFENDER
BASEBALL NEW
BATTLE CITY
BATTLE CITY2
BEANKIDS
BILLIARD
BINARY LAND
BIRD WEEK
BITHA
BLACK WHITE CHESS
BLOCK PUZZLE
BOMBER MAN
BOMB KING
BOMB SWEEPER
BOUNCE
BOX WORLD
BRUSH ROLLER
BUBBLE
BUGBEAR
BUG'S WAR
BURBLES
BURGER TIME
BURROW EXPLORER
CANNONADE
CARE BEAR
CHACK'N POP
CHOUJIKUU YOUSAI
CIRCUS CHARLIE
CITY CONNECTION
DONALD MAGIC
COBRA OF SKY
COLCOTHA
COMBATA
CONQUEROR
CONTE ENEGY
CONVECTION
CORRIDOR
CRISIS
CRYPT CAR
CUB ADVENTURE
CUTE FISH
DADA
DARK CASTLE
DEFENDER2
DEFENSIVE
DEFLOWER
DENGER ZONE
DEPTH BOMB
DEVILDOM DOOM
DEVIL RIDER
DEVIL WORLD
DIAMOND
PLUSH DOG
DIAMONDS
DICE
DIG DUG
DINOSAUR
DISCUS PUT
DOMINOES
FLY ON CLOUD
DRAGON DEN
DUNE WAR
EGGS
EIDOLON'S REVENGE
EIGO ASOBI
ENCHANTER
EXCITEBIKE
EXERION
F1 RACE
FIELD COMBAT
FIGHTER
FINAL MAN
FIRE BASE
FISHER
FISH WAR
FIVE CHESS
FIVE DAYS
FORMATION Z
FRANTIC MOUSE
FREECELL
FRONT LINE
FRUIT
FRUITDISH
FUTURE TANK
GALAGA
GALAXIAN
GALLAGANT
GARDEN WAR
GATE
GHOST PALACE
GLOMMY CHESS
GOBANG
GOBLET TOWER
GOLD DIGGER
GOLF
GOLFER
GOMOKU
GOMOKU NARABE
GROT KID
HALLIHOO
HAPPY ADVENTURE
HEXAPOD NEW
HEXAPOD WAR
HIGH JUMP
HIT MOUSE
HOBBS VOYAGE
HOODLE
HOT SPEED
HYPER OLYMPIC
HYPER SPORTS
FINALY LAND
IKKI
IQ CHAMPION
JAVELIN
JEWELRY
JOUST
JUNGLY GUY
KARATEKA
LABYRINTH
LEVIN ACTION
LIDO
LINK
LODE RUNNER
LODE RUNNER2
LONG JUMP
LUNAR BALL
LUNATION
MACROSS
MAD XMAS
MAGIC BUBBLE
MAHJONG
MAN IN RED
MAPPY
MARS
MARS MAN
MAZE
MAZE MAID
MILLIPEDE
MINE
MOTOBOAT
MOVE BOX
NIBBLES
NIGHT ARROW
NINJA KUN
NUTS MILK
OLD MAID
ORCHARD KAVASS
OTHELLO
PAIGOW
PANZER ATTACK
PATHWAY
PATTERNMAKER
PENGUIN
PENTA BASE
PILLAR
PINBALL
POBBLE
POKER
POLAR BAT
POOYAN
POPEYE
POPEYE J
PUZZLE
PYRAMID
RADISH FIELD
RAIDON BUNGELING BAY
RESCUE KUCK
RESISTANT
RISKER
ROAD FIGHTER
ROBOT
ROGE BRER
RUDDER
RURAL GOBLIN
SANTA CLAUS
SEASON GARDEN
SEA WAR
SHOOT
SHOT PUT
SHREW MOUSE
SILENT HUNTER
SKY DESTROYER
SKY INVADER
SMALL DINOSAUR
SMALL FRUIT
SNOWBALL
SPACE ET
SPACE WAR
SPAR
STAR
STAR FIGHTER
STAR FORCE
STAR GATE
STRAFE
STUB GAME
SUPER ARABIAN
SURFACE FIRE
TACTFUL
TACTFUL MOKEY
TANK A1990
TENNIS
TETRIS
THE ARCHER
THE FARMER
TIP MOTO
TNT
TRANSMISSION
TRIPLE JUMP
TROJAN
TROOPER
TURTLES
TWIN BOAR
TWIN CARDS
TWIN COPTERS
TWIN FISH
UFO RACE
UNDERSEA ARENA
URBAN CHAMPION
WARPMAN
WARRIOR
WIZZY
WRESTLE
X RACING
YIE AR KUNG FU
ZERO GRAVITY
ZIPPY RACE
"""), "")
        "beijuehh" -> Entry(lines("""
Racing Car
Helicopter
Space Defend
Collect Fruit
Pong
Ice Zone
Bear Hockey
Galaxy Bear
Space Power
Brick Breaker
Rolling Home
Ballanza
West Cowboy
Nimble Stones
Jumping Ball
Earth Defense Force
Punch Out
Hula Hoop
Burger Time
Strike the Wall
Bombing Ball
Cliff Hanging
Crashing Party
Rolling Maze
Drift
Obstacle Race
Shooting
Undersea War
Tank Tank
Space Defence
Parachute
Frogger
Meteor Alert
Tomb Hunter
Crazy Ball
Switchman
Flag Match
Snow Storm
Sky Up
Cat's Guide
U force
Bailout Blocks
Rescue
Deep Sea Fighting
Mummies Tomb
Pinball Adventure
Ghost House
Skating Penguin
Super Spy
Chicken's Adventure
Ocean Adventure
Down 100 Layer
Up 100 Layer
Return Capsule
Rope Dancer
Earn Stars
Riding Hunt
Hunting
Bumper Cars
Dance Party
Insect Crab
Snow Blaster
Puzzle Pieces
Diamond
Slot Machine
Blackjack
Change Cup
Make Hamburger
Fireman
Waiter Please
Falling Fruit
Funny Golf
Fruit Mahjong
Eat Bean
Beer Master
Balloon Archer
Ice Cream
Balance Ball
Doctor
Casino Pinball
Cyclotron
Labyrinth
Horse Shoe
Bag Shot
Lawn Darts
Cubic Candy
Growing
Grass Cutter
Shark Story
Crazy Hit
Hit Mouse
Ring Game
Circus
Soccer Clear
Monkeys
Chumbers
Spelling Wheel
Word Finder
Insect Hall
Learn Number
Little Florist
Size and Weight
Number Memory
Toy Shop
Balloon
Gym Dancing
Cliff Overhang
Flying Jump
Dream Skipping
Hurdle Race
Running
Trampoline
Virtual Football
Header
Table Football
High Jump
Long Jump
Shot
100M Race
Power Kick
Dribble
Short Pass
First Kick
Penalty Kick
Head Butt
Goal
Double Sculling
Cut Wood
Cycling
Sit up
Vaulting Horse
110M Hurdle
Air Hockey
Driving Range
Beach Soccer
Archery
Triple Jump
Javelin Throw
Freestyle
Weight Throw
Mind Link
Stone Age
Balloon Pupo Pupo
Monsters Party
Fruit Forest
Photo Hunt
Match Pic
Jump Chess
Rescue the bees
Freecell
4 Score
Flower Power
Tic Tac Toe
Treasure Hunt
Steam Bubble
Memory Challenge
Parking Out
Dogs Training
Bubbles
Bubble Dragon
Cross the river
Pocket Change
Anti Gravity
Silver Sphere
Cow Go Home
Open Door
Chess
Sea Fighter
Color Stone
Chinese Checker
Home Journey
Spin Match
Super Brick
Happy Smile
Button Jumper
Pass Maze Road
Funny Face
Exerslides
Railway Builder
Pipe Worker
Cross Street
Mine
Picture Puzzle
Flying Block
Maze
Magic Box
Russian Blocks
Sudoku
Happy Zoo
Apple Chess
Five Chess
Number Guess
Wisdom
Solitaire
Bump Bump
Jewel Master
Hexxagon
Mancala
Backgammon
Animal Chess
Brain Age Test
"""), "Six sections of the menu, one after the other.")
        "bornkidh" -> Entry(lines("""
Rolling Home
Ballanza
Nimble Stones
Burger Time
Strike the Wall
Bombing Ball
Cliff Hanging
Crashing Party
Rolling Maze
Drift
Obstacle Race
Undersea War
Switchman
Bailout Blocks
Rescue
Mummies Tomb
Chicken's Adventure
Return Capsule
Rope Dancer
Earn Stars
Diamond
Change Cup
Make Hamburger
Waiter Please
Falling Fruit
Balance Ball
Cubic Candy
Growing
Shark Story
Crazy Hit
Hit Mouse
Ring Game
Soccer Clear
Insect Hall
Learn Number
Little Florist
Size and Weight
Number Memory
Toy Shop
Power Kick
Dribble
Short Pass
First Kick
Penalty Kick
Head Butt
Goal
Double Sculling
Cut Wood
Cycling
Sit up
Vaulting Horse
110M Hurdle
Air Hockey
Driving Range
Archery
Weight Throw
Mind Link
Fruit Forest
Rescue the bees
Freecell
Dogs Training
Bubbles
Bubble Dragon
Cross the river
Silver Sphere
Open Door
Chess
Chinese Checker
Home Journey
Spin Match
Super Brick
Happy Smile
Pass Maze Road
Funny Face
Railway Builder
Pipe Worker
Cross Street
Flying Block
Magic Box
Russian Blocks
Happy Zoo
Five Chess
Wisdom
Bump Bump
Jewel Master
"""), "Six sections of the menu, one after the other.")
        "d12power" -> Entry(lines("""
ADVENTURE ISLAND4
MEGA MAN3
ADVENTURE ISLAND2
ADVENTURE ISLAND3
BANANA PRINCE
BUBBLE BOBBLE PART2
CHIP DALE1
CONTRA
CROSS FIRE
DARKWING DUCK
DOUBLE DRAGON2
DOUBLE DRAGON3
GUN NAC
NINJA GAIDEN2
TRAIN PURSUE
ABNORMITY MAN
MAGIC GLAIVE
VOLCANO ADVENTURE
TRUMP FIGHTER
DARK AGES
POCKET MONSTER
SNOW BROS
SUPER CONTRA
SUPER CONTRA7
PAC MANIA
1942
ABSCONDEE
ADVENTURE ISLAND
AETHER CRUISER
AIR ALERT
AIRWAY
ALADDIN3
ANGRY BIRD
ANGRY BIRD3
ARKANOID
CRYSTAL  BALL
POOL
CUEIST
ARKANOID 2
CRYSTAL BALL 2
POOL 2
CUEIST 2
ARKANOID 9
ARKANOID 10
ASTRO ROBO SASA
BABEL
BACKSTROKE
BALLOON SHOOT
BALTRON
BATTLE
BENTHAL
BICYCLE
BLOB MUNCHER
HEXA
BOLT ACTION
BUMP'N' JUMP
BURAI FIGHTER
B WINGS
CHALLENGER
FRUIT PIG
CHINESE CHECKERS
CHINESE CHESS
CHUBBY CHERUB
CONTEST
DANGER BRIDGE
DESTROYI
DOUGH BOY
DRAGON
DRINGLE
ARGUS
DUCK
ELEVATOR ACTION
EXED EXES
FALLING BLOCKS
FINAL BLOOD
FIRE DRAGON
FLAPPY
COPS AND ROBBERS
RAILLERY
GOBLIM
FLAPPY 3
RAILLERY 3
FOOTBALL
FREESTYLE STROKE
FRUIT GIFT
GALG
GEIMOS
GOODHAND
GOONIES
GRADIUS
GREEDY
GYRODINE
GYROMITE
HARRY POTTER
HASSLE
HELLO KITTY
HURRY BURRY
HYDLIDE
FEAR MASTER
IGO MEIKAN
IGO SHINAN
JUMPING KID
LADANGEL
LITTLE HAG
LITTLE RED HOOD
LOT LOT
LUCKY BALL
BOAT RACE
MAGIC MATHE MATIC
MAGMAX
BUG CATCHER
SOLOMON'S KEY
THE NEW TYPE
THE CROODS
MAD MAGIC
PRIMITIVE MAN
MIGHTY BOMB JACK
MOUSE SNARE
MS PAC MAN
MUSIC MOMENT
MYSTERY QUEST
NINJA2
OBAKE NO Q TAROU
OCTOPUS
ONYANKO TOWN
PACHI COM
PAC LAND
PANZER FLY CAR
PENGUIN KUN WARS
PLANTS VS ZOMB
PORTER
POWER ROBOT
PRO WRESTLING
ROAD WORKER
ROUTE16 TURBO
SCORING
SEAPORT GUARL
SEICROSS
SKY KID
SLALOM
SLOTS
SOCCER
SOLDIER
SON SON
SPARTAN X
SPELUNKER
SPY VS SPY
SQOON
SQUEE
STAR
STAR LUSTER
SUBMARINE
SUPER MARIO BROS
TAG TEAM WRESTLING
TETRIS2
THE LEGEND OF KAGE
THE PENGUIN SEAL
UU WEAPON
TINY TOON
TO TO
BUG
TOY BRICKS
TRUMP TANK
TWIN BEE
UPIN IPIN ADVENTURE
VAN_1
VIOLENT
VOLGUARD2
TUNNY
WORLD CUP2000
WRECKING CREW
XEVIOUS
100M DUSH
10 YARD FIGHT
110M HURDLES
4 MAHJONG
ADDITION
AETHER
AETHER FIGHTER
AETHER KAVASS
AIMLESS
ANTIQUARIUM
ANGEL
ANTARCTIC ADVENTURE
ARABIAN
ARCHERY
ARENA
FLY ON CLOUD
EGGS
AQUARIUM
BASEBALL
BATTLE CITY
BATTLE CITY2
BILLIARD
ANGLER FISH
BIRD WEEK
BITHA
BLACK WHITE CHESS
BOMB
BOMBER MAN
BOMB KING
BOMB SWEEPER
BOUNCE
BOX WORLD
BRUSH ROLLER
BUBBLE
BUG'S WAR
BURBLES
BURGER TIME
BURROW EXPLORER
CHACK'N POP
CHOU JIKUU YOUSAI MACROSS
CIRCUS CHARLIE
CITY CONNECTION
CKAAAN18
CLU CLU LAND
COBRA OF SKY
COLCOTHA
COMBATA
CONQUEROR
CONTE ENEGY
CORRIDOR
CRISIS
CRYPT CAR
CUB ADVENTURE
CUTE FISH
DADA
DARK CASTLE
DEFENDER2
DEFLOWER
DENGER ZONE
CANNONADE
DEVIL RIDER
ARCHER
DIAMOND
DIAMONDS
DICE
DIG DUG
DINOSAUR
DISCUS PUT
BOMB DROP
RURAL GOBLIN
STUB GAME
SUPER ELF
SHOOT MATH
DRAGON DEN
DUNE WAR
EIGO ASOBI
ARCTIC HUNT
EXERION
F1 RACE
FIELD COMBAT
FIGHTER
FINAL MAN
FIRE BASE
FISH WAR
FIVE DAYS
FORMATION Z
FREECELL
FRONT LINE
FRUIT
FUTURE TANK
GALAGA
GALAXIAN
GALLAGANT
GARDEN WAR
GATE
GHOST PALACE
GLOMMY CHESS
GOBLET TOWER
GOLD DIGGER
AWFUL RUSHING
ASSART
PATTERNMAKER
BATTLEFIELD
GROT KID
HALLIHOO
HIGH JUMP
HIT MOUSE
HOBBS VOYAGE
CARE BEAR
HOT SPEED
HYPER OLYMPIC
HYPER SPORTS
ICE CLIMBER
IKKI
IQ CHAMPION
JAVELIN
JEWELRY
JOUST
KARATEKA
LEVIN ACTION
LIDO
LODE RUNNER
LODE RUNNER2
LONG JUMP
LUNAR BALL
MACROSS
MAD XMAS
MAGIC BUBBLE
PLUSH DOG
MAN IN RED
MAPPY
MARIO BROS
MARS
MARS MAN
MAZE
MAZE MAID
MILLIPEDE
MINE
MOVE BOX
NIBBLES
NIGHT ARROW
NINJA KUN
SWIRL
OLD MAID
OTHELLO
PAC MAN
PAIGOW
PATHWAY
PENGUIN
PENTA BASE
PILLAR
POBBLE
POKER
POLAR BAT
POOYAN
POPEYE
POPEYE J
PUZZLE
PYRAMID
RADISH FIELD
RAIDON BUNGELING BAY
RESCUE KUCK
RISKER
ROAD FIGHTER
ROBOT
PROPELLER
RUDDER
SANTA CLAUS
SEA WAR
SHOOT
SHOT PUT
SILENT HUNTER
SKY DESTROYER
SKY INVADER
SMALL FRUIT
FRUIT DISH
SPACE ET
SPACE INVADERS
SPACE WAR
SPAR
STAR FIGHTER
STAR FORCE
STAR GATE
STRAFE
SUPER ARABIAN
SURFACE FIRE
TACTFUL MOKEY
TANK A1990
TENNIS
THE ARCHER
THE FARMER
BEANKIDS
TNT
TRANSMISSION
TRIPLE JUMP
TROJAN
TWIN CARDS
TWIN COPTERS
TWIN FISH
UFO RACE
UNDERSEA ARENA
BEAVER
WARPMAN
WARRIOR
WRESTLE
X RACING
YIE AR KUNG FU
ZIPPY RACE
SEA ADVENTURE
HAPPY ADVENTURE
FOREST ADVENTURE
HAPPY ISLAND
SUPER ADVENTURE
HELLFIRE
FINAL MISSION
JUNGLE EXPLORE
BOAR FORESTBV
DANGER ZONE
SPELUNK
KING RETURN
OCCULT ISLAND
JOKUL TRIP
SECTION-Z
STORTIE
HOT BOY
DRAGON QUEST
CROSS-PACIFIC
NIX
BLAZE HILL
CONTRA 30P
JUNGLE CONTRA
LOOP GUN
SHOT GUN
BASE1 CONTRA
WATERFALL
BASE2 CONTRA
SNOW FIELD
ENERGY ZONE
HANGAR
ALIEN'S LAIR
HOT FIGHTER
A PROJECT
SECRET ACTION
EMISSARY 007
"""), "The box counts 416.")
        "bkid218" -> Entry(lines("""
AIRDROP
SEA WOLF
AERONAVAL WAR
ANGRY PIGS
THE BIRD HOME
MATCHSTICK MAN
PUSH BOXES
PI WANG
RUNNING EVERYDAY
DIFFERENCE X
OUTLINE
KILL ZOMBIES
RECEIVE APPLES
NUMBER TAXIS
EATTING BALLS
EATTING WORMS
CLEAR MAP
AIR-RAID WARDEN
RISK-KING
ANGRY PLANTS
CS-FIRE
THE AGENT
MAGIC BALL
JUMPING FROG
MOUSE JUMPING
CROSS RIVER
DIFFERENCE
TOXOPHILY
SHOOT HEXAPOD
MOVING BALLS
FLYING DISK
MIRROR GAME
SHOOT PENGUINS
BEAT PIG
HAMMER CHICKEN
SHOOT BIRDS
SKY WAR
MISSING ANIMAL
SERIATION
COUPLE PLANTS
SAME BIRDS
SAME ANIMALS
MUTATIVE MAZE
ELUDE BALLS
MONKEY RUNNING
FLYING BULLET
RECEIVE GIFT
SETTLE PUZZLE
SAVE BEARS
BRAVERY BIRDS
HUNGER FROG
GREEDY JARRY
MAGIC STONE
DONKEY KONG
DESTROY HUBBLE
FLYING BULLET X
MUSHROOM BALL
TANK WAR
COLOR BALLS
FIND BOMBS
SWEEP MINE
BOMB SWEEPER
LUCKY BOX
IMPOSSIBLE
CHAIN REACTION
WISDOM HEART
DEMON WARRIOR
BEWARE CROSS
BLOXORZ
BOLDLY EGG
BRICK
COMPOUND PICTURE
ENEMY ON ALL SIDES
DESTORY BRICKS
TETRIS
CONNECT FOUR
FROG JUMP
FRUIT MACHINE
FRUIT SKEWER
SHOOT MONSTER
MAGIC PIC
MUSHROOM ARRAY
CARTOON ARRAY
MONTEZUMA
MONTEZUMA X
SEICROSS
OTM PICK FRUIT
AIR INTERCEPT
TOUPPER
TOLOWER
AERIAL DEFENCE
AERIAL DEFENCE X
CAT AND MOUSE X
WING DREAM
COLONY WAR
BALLON WAR
DOMAIN WAR
MARS MISSION
AIR FIGHT
ROCKET MAN
GANG TIE Y
KARTRIDER
FLYING BROOM
RECEIVE EGGS
GREEDY SNAKE
BRIGHT STONE
SHOOT FRUIT
DISAPPEAR BIRDS
MELONS BOWLING
RECEIVE FRUIT
DISAPPEAR BOXES
BIRDS BOMB
FRUIT KNIGHT
CATCH CHICKEN
APACHE OVERKILL
CAR PARKING
SHOOT ZOMBIES
RACING MOTOR
RACING CAR
PORTER
SLALOM
CIRCUS CHARLIE
ELEVATOR ACTION
GUESS PLANTS
GIVE ME WATER
BEER WAITRESS
BAGGAGE CLAIM
CAYMAN WASHING
DEAL OR NO DEAL
THE GREAT ESCAPE
TOWER DEFEND
TIC TAC TOE
OWL COMBAT
STAR WARS
RAIDEN
WARS OF ISLANDS
CUBIX
WALL BALL
THE WALL
THREE RABBITS
COLOR STONE
PROTECT FOREST
AIR WAR
EVERYDAY ELIMINATE
EVERYDAY ELIMINATE X
COUPLE ANIMALS
COUPLE EVERYDAY
SHOOT BALLS
SUDOKU
RISKER
BEAR VS BALD
NS-TOWER
NS-SHAFT
JUMPING PANDA
GANG NAM RUN
ANGRY CHICKEN
ANGRY CHICKEN X
WHERE ARE WE GOING
BLOBS
FROG JUMP X
TWIN SHOT
RESOURCE WAR
CAT AND MOUSE
THE FTPUNK
DUCK THIEF
TOM VS JARRY
WOLF VS RABBIT
GREEDY BOIES
2048
CHINA DYNASTY
DANCER TRACE
CRAZY DANCER
DANCER ATTACK
JUMPING OVER
MONKEY JUMP
FISHING
TRANS
GROUNDER
HURDLE
ROBOT ROUNDUP
RABBIT ROUNDUP
DINOSAURS WAR
MARY WORK
NORMANDY DISEMBARK
FLAPPY BIRD
FOOL BIRD
ICE AND FIRE
FOOTBALL GAME
NO ONE DIE
ARCHER MARSTER
CRAZY MUSHROOM
CRAZY RABBIT
CAT AND MOUSE Y
TWO MOUSES
ICE BUCKET
FEED CAYMAN
DEATH KISS
PUZZLE HOUSE
SQUIRREL RUN
MONKEY RUN
BOMB SNAKE
COUNT MONEY
WIPE STAR
COUNT MONEY X
AFLAME PLANT
ROCK ROCKET
ROCK ROCKET X
RACING BOAT
RAPID REACTION
FIGURE
FLASH MEMORY
QUICK MASTER
COLOR IMPRESS
CUBIC TOWER
MOUNTAIN BIKING
BAMBA
SCOOTER
FLYING HIGHER
GLEDE CATCH CHICK
GRAVITY BOY
CLIMBING BOY
JUMPING BOY
COOL BOY
COOL BOY X
STAMP GLASS
RUNNING MEN
RUNNING FRIENDS
DEFEAT FLY
FISH POND
DRAGON
RABBIT EAT ICE CREAM
OTM BIT MONSTER
FIND THE DOOR
LITTLE APPLER
REVENGE CATER
FEEDING FRENZY
LEGEND OF NEZHA
BLACK SHOOTER
LITTLE THIEF
CADILLACS DINOSAURS
EXCHANGE SCORE
"""), "")
        "cybrtvfe" -> Entry(lines("""
Auto X
Totally Jet
Motor Rally 2
Jet Rush 2
Speed Runner
Go Kart
Tiger Rescue
Lightning Plan
Deep Storm
Rapid Stream
Missile Command
Busy Bong
Squirrel Bobble
Yummy
On N Off
Magic Cube
Final Round Tennis
Smart Frog
Hide and Seek
Egg Collector
Hanoi Tower
Box Puzzle
Treasure Hunt
Zippy Froger
Sodoku
Find Pairs
Go Bang
Go Home
Blue
Find the Way
Finger Dancing
Cooking Chaos
Wobble
Ballroom Bonanza
Pumpkin Surprise
Starry Night
Thingamubobs
Surf Adventure
Pearls
Buttons and Baubles
Sea Urchin Symphony
Quick Move
Make Way
Brain Explode
Garden Weeder
Winlinez
Happy Farm
Jump Frog
Green Magic
Jewel Master 2
Jewel Fever 2
Ball Blaster
Super Move Quest
Fruit Fall
Puzzle Pop
Bump Jump
Caddie
Crazy Addtion
Feed Sort
King's Travels
Potion Commotion
Lucky Hunt
Sheep-Dog Day
Milk Mania
Shanghai
Get the Meet
Rotating Puzzle
Lucky Que
Crazy Puzzle
Jigsaw Puzzle
Pinball Fish
Ice Climber
Fire Fighter
Bomb Hero
Pop Ball
Bump Bomb
Mr. Onion
Mission
Defence Mission
Toy Kingdom
Dragon
Win or Lose
Pool Pro
Seek the Resources
The Lost World
Plumber
Pank Rock
Manic Troll
Tutelary
Hot Drop
Brave Kaka
Hectic Hay Bales
Loco-Coconuts
Final Escape
Go, Smile
Hero Legend
Campaign
Snowball Warfare
Skating Warrior
Slot Machine
Black Jack
Video Poker
Caribbean Stud
Texas Hold'em
Dragon Dice
"""), "Racing, shooting, wits, puzzle, action and casino, one after the other.")
        "cybrtvbb" -> Entry(lines("""
Beauty
Fashion Design
Design Room
Photo Studio
Photo
Pinball Fish
Hide and Seek
Busy Bong
Hanoi Tower
Super Move Quest
Sodoku
Milk Mania
Find Pairs
Go Home
Brain Explode
Zippy Froger
Finger Dancing
Blue
Crazy Addition
Go, Smile
Box Puzzle
Win or Lose
Ballroom Bonanza
Go Bang
Jump Frog
Magic Jelly
Make Way
Quick Move
Feed Sort
Pumpkin Surprise
Potion Commotion
Lucky Hunt
Egg Collector
Sheep-Dog Day
Puzzle Pop
Buttons and Baubles
Winlinez
Happy Farm
Smart Frog
Garden Weeder
Wobble
Final Round Tennis
Ice Climber
Plumber
Bomb Hero
Seek the Resources
Mr. Onion
Toy Kingdom
Mission
Pop Ball
Find the Way
Brave Kaka
Treasure Hunt
Starry Night
Campaign
Cooking Chaos
Hectic Hay Bales
Loco-Coconuts
Surf Adventure
Pearls
Thingamubobs
Bubble Blaster
Jewel Master 2
Dream Bubble
Squirrel Bobble 2
Jewel Fever 2
Bump Jump
On N Off
Yummy
Rotating Puzzle
Lucky Que
Buried-Bone Treasure
Caddie
Travels
Sea Urchin Symphony
"""), "Casual, wits, action and puzzle, one after the other.")
        "cmpmx10" -> Entry(lines("""
Space Craft
Dingle Hunt
Ocean Fantasy
Gem World
Zodiac Dreamers
Ocean Quest
Code Eagle
Double Punch
Pop Ball
Go Go Go
Save A Queen
Go Soccer
"""), "")
        "cmpmx11" -> Entry(lines("""
Bubble Blaster
Jewel Master
Night Wings
Space Castle
Move Fun
Push the Box
Hero Legend
Win or Lose
North Salvation
Mini Golf
Hard Win
Gear Race
"""), "")
        "c64dtv" -> Entry(lines("""
Alleykat
California Games
Championship Wrestling
Cyberdyne Warrior
Cybernoid
Cybernoid II
Eliminator
Exolon
Firelord
Gateway to Apshai
Head the Ball
Impossible Mission
Impossible Mission 2
Jumpman Junior
Marauder
Maze Mania
Mission Impossibubble
Nebulus
Netherworld
Paradroid
Pitstop
Pitstop 2
Ranarama
Speedball
Summer Games
Super Cycle
Sword of Fargoal
Uridium
Winter Games
Zynaps
"""), "")
        "colecofl" -> Entry(lines("""
Alphabet Zoo
Aquattack
Artillery Duel
Bankruptcy Builder
Blackjack Poker
Blockade Runner
Brain Strainers
Bump'n'Jump
Choplifter!
Cosmic Avenger
Crown Jewels 2
Crown Jewels 3
Destructor
Dragonfire
Evolution
Fathom
Flipper Slipper
Fortune Builder
Frantic Freddy
Frenzy
Gateway to Apshai
Gust Buster
Jumpman Junior
Jungle Hunt
Mecha-8
Miner 2049er
Module Man
Monster Masher
Montezuma's Revenge
Moonsweeper
Motocross Racer
Mountain King
Ms Space Fury
Nova Blast
Oil's Well
Omega Race
Pepper II
Princess Quest
Quintana Roo
Rolloverture
Sammy Lightfoot
Schlange
Search for Jewels
Shunting Puzzle
Sir Lancelot
Slurpy
Space Fury
Space Panic
Squish'em Sam
Super Cross Force
Telly Turtle
The Dam Buster
The Heist
Threshold
Tomarc the Barbarian
Tournament Tennis
Venture
War Room
Wing War
Zaxxon
"""), "")
        "arcadege" -> Entry(lines("""
Airborne Alien
Balloon Boy
Earth Shaker
Elvish Boy
Flag Match
Forest Adventure
Gather Eggs
Glide Object
Hell Marksman
Jumping Eggs
Mini Fighter
Monkey Brothers
Seize Jewelry
Jumping Boy
Space Gyro
Tortoise Run
West Cowboy
Wizard Jump
Flying Through Flowers
Full Moon Night
Brain Challenge
Busy Crossroad
Button Jumper
Dogs
Color Stone
Fill Gad Cylinders
Mine Sweeping
Parking Lot
Pop Flower
Puzzle Connection
Sea Fight
Shudu (Sudoku)
Spirits of the Deep
Super Brick
Super Memory
Unexpected Visitor
Color Stone Loops
Maze Combination
Earn Stars
Pass Maze Road
Return Capsule
Benthal Jewel
Brick Blaster
Cartoon Dog
Crossing
Diamond Forest
Fishing
Jumping Mary
Linking Pet
Cartoon Puzzle
Move Box
Open Gold Box
Pair Match
Piano
Picture Matching
Stacked House
Colorful Box
Chicken Chase
Gas Station
Gigi Cooking
Gigi Doll
Gigi Mall Elevator
Gigi Wardrobe
Hair Stylist
Makeup Artist
Play Costume
Slot Machine
Super Pizza
Baseball
Basketball
Boxing
Crazy Moto
Curling
Darts
Fencing
Golf
GT Racing
Horse Racing
Ice Hockey
Q Car
Rally
Swim
Table Tennis
Tennis
Trampoline
Bowling
Run
Balloon Archer
100 Floor
Balance Ball
Big Shot Checker
Black Jack
Car Bomb
Chess
Cups Changing
Find Fault
Freecell
Gobang
Modern Crisis
Pinball
Pocket Change
Table Football
"""), "", numbered = false)
        "cdlyoko" -> Entry(lines("""
Aelita Space War
Ulrich Adventures
Yumi Move Box
Fighter Odd
Code Lyoko Memory
Benthal Jewel
Brick Blaster
Gather Eggs
Diamond Forest
Color Bead Loops
Sub Warfare
Monkeys
Happy Night
Jack Adventure
Forest Adventure
Tennis
Bowling
Table Tennis
Mini Soccer
Trampoline
Rally
GT Racing
Paopao
Highway Racing
Track Racing
"""), "The five zones, one after the other.")
        "dancmix3" -> Entry(lines("""
Family Party (Mix Party 2nd Remix)
Mouse Killer
Turtle Mania
Line-Up Chess
"""), "", numbered = false)
        "dbdancem" -> Entry(lines("""
Asteroid Racers
Hiphopscotch
Snowstorm
Duck & Dodge
Hurdle Challenge
Radium Star
Firestorm
Riptide
Vortex
"""), "", numbered = false)
        "ddmmeg12" -> Entry(lines("""
Pass Us By
Tengo un Novio Tantriko
Don't Cha
Girls Just Want to Have Fun
Shot Put
High Jump
Long Jump
100 Meter Dash
Earth Defense Force
Hot Feet
Cyclotron
Casino Pinball
"""), "", numbered = false)
        "dnce2000" -> Entry(lines("""
# Songs
Cup of Life
Bad Girls
Boom Boom Dollar
Boys
Lemon Tree
Mr. Wonderful
Oh! Carol
The Beautiful World
Follow the Sun
Phil Goroonsummer Love
My Heart Will Go On
You Are My Sunshine
Shalala
Butterfly
Love Me Tender
Kankouna Beat - The Girl Next Door
Have You Never Been Mellow
If You Were Here
# Medleys and a game
Two-song medleys 1 to 3
Three-song medleys 1 to 5
Kids Foot (GAME 1)
"""), "", numbered = false)
        "dnv200fs" -> Entry(lines("""
# Puzzle
SHUDU
MOVE BOX
COLOR STONE
FREECELL
GOBANG
MINE
PARKING LOT
DOGS
ROLLING BOX
BIG SHOT CHECKER
SEA FIGHT
BUILD ROAD
PUZZLE CONNECTION
TRANSMOVER
POCKET CHANGE
BRAIN CHALLENGE
SHAPE SWITCHER
MAZE OF DOORS
SUPER BRICK
PANDA LABYRINTH
CHESS
LINK WATER PIPE
CLASSIC TANGRAM
SILVERSPHERE
BOMB CHAIN UNLIMITED
SEVEN
MOVE SQUARES
PUZZLE BALL
BUTTON JUMPER
EARN STARS
FILL GAD CYLINDERS
FUNNY FACE
HAPPY SMILE
PASS MAZE ROAD
RETURN CAPSULE
TELESCOPE POLE
# Action
HARE FIGHTER
JUMPING MARY
ROBOT WAR
WEST COWBOY
BALLOON BOY
CRAZY FIGHTER
JUMPING BOY
RESCUE PETS
CROSSING
CLIMBING EXPERT
JACK ADVENTURE
SEIZE JEWELRY
GREEDY GIRL
SPRING MICE
ROPE SKIPPING
POOL PARTY
ELVISH BOY
STAR WAR
SAVE THE FALLEN
HELL MARKSMAN
ANTI GRAVITY ROBO
AIRBORNE ALIEN
GLIDING APPLE GIRL
JUMPING BALL
MAD BALL
CRAZY TANK
GLIDE OBJECT
DUDU RUSH
EARTH SHAKER
FLY THROUGH FLOWERS
FULL MOON NIGHT
MONKEY BROTHERS
# Venture
SUPER MEMORY
BLACK JACK
GATHER EGGS
CUPS CHANGING
SLOT MACHINE
BEER MASTER
FOLLOW ME
ON FIRE
GOOD FISHERMAN
OPEN GOLD BOX
GAS STATION
CAKE STORE
BRAIN AGE TEST
FOREST ADVENTURE
PIRATE LANDING
CAFETERIA
WATER RESCUE
HEROBOY
TOWER DEFENSE
ICECREAM
LEARNING FRUITS
LEARNING FOOD
LEARNING ANIMALS
LEARNING CLOTHES
LEARNING SPORTS
LEARNING VEGETABLES
LEARNING BODY
LEARNING TOYS
LEARNING FAMILY
LEARNING OCCUPATION
LEARNING TRANSPORTATION
LEARNING SCHOOL
LEARNING STATIONERY
# Table
100 FLOOR
SUB WARFARE
BUBBLE DESTROYER
BALLOON SHOOTING
UP STAIRS
MAZE COMBINATION
PRECIPICE
MONKEYS
HAPPY NIGHT
BUMPER BALLS
CASTLE SMASHER
ESCAPE THE TRAP
SPIN MATCH
HERCULEAN GUY
CARTOON PUZZLE
GOLD MINER
JUMPING EGGS
X TRAINING
SUPER PIZZA
EAT BEAN
BLOCK CONSTRUCTION
FRUIT FAMILY
WONDERFUL POMPON
NIMBLE STONE
BOMBMAN
SUICIDE SQUAD
OVERMAZE
FOUR BOXES
UPPERCASE LETTERS
LOWERCASE LETTERS
NUMBERS
FIND THE LARGEST NUMBER
NUMBER SEQUENCE
MISSING LETTERS
FIND THE PICTURE
FIND THE WORD
# Sport
RALLY
GT RACING
HIGHWAY RACING
TRACK RACING
MOTORBOAT
MINI SOCCER
TABLE FOOTBALL
ARCHERY
CRAZY PUSH
MOTOCROSS
DODGEBALL
BEACH VOLLEYBALL
FLAG MATCH
JAPANESE SUMO
TANKS PK
PIGGY GOLF
HORSE RACING
BALANCE BALL
BALLOON ARCHER
# Relax
BENTHAL JEWEL
LINKING PET
HOMWARD JOURNEY
FIND FAULT
PAIR MATCH
BRICK BLASTER
MINIBEE
CARTOON MATCH
30 DEGREE
PAOPAO
DIAMOND FOREST
COLOR BEAD LOOPS
MAGNET BOY
CAKE PARTY
SUPER PORTER
PAPER PLANES
PALACE GUARDIAN
IQ COW
THROW THE COINS
AIR DEFENSE
BUBBLE SHOOTER
COLORFUL BOX
FISH KILLER
PINBALL
POLAR BEAR
FIND THE SHAPE
COLORS
FIND THE DIFFERENCES
SOUND
WHAT GOES TOGETHER
LEARNING RHYTHM
LEARNING TIME
MATCHING
FIND THE LAW
MEMORY TEST
HIDE AND SEEK
WHICH ONE IS REDUNDANT
FIND THE OTHER PART
FIND THE FIGURE
TANGRAM
DIVIDE COOKIES EVENLY
FIND THE MOST HEAVY
PERCUSSION
WHAT IS THE MOST
"""), "Pick a group with left and right, A to go in.", numbered = false)
        "dturbogt" -> Entry(lines("""
Big Racing
V R Racing
Fast Race
GP Race
Bump Car
Dump Lorry Race
Excel Racing
Road Star
Gear Race
Motor Rally
Road Bumper
Runner Car
Speedy Way- X
Truck Race
Aero Engine
Birdie Nest
Bolt Fighter
Build up Road
Catch the Egg
Challenge 100
Crazy Hit
Dart Champion
Dragon Fire
Elfland
Fire Fighter
Fish Catcher
Golden Arrow
Grass Cutter
Insect Chase
Jewel Master
Jumping Ball
Last Cabra
Loop Tennis
Move Fun
Ocean Quest
Paint Master
Pet Shop
Pinball Track
Push the Ball
Racing Boat
Sea War
Smart Escape
Space Castle
Spin Ball
Star Ally
Super Surfing
Ultra Doggy
Valiant Rescue
Wison
Zero Tiger
"""), "The races come first, the other games from 15 on.")
        "dvnimbus" -> Entry(lines("""
86 Mega Man
87 Mario Bros
88 Mitsume Ga Tooru
89 Monster In My Pocket
90 Ms Pac Man
91 Nekketsu Hockey Bu
92 Nekketsu Shin Kiroku
93 Ninja Kun
94 Ninja Ryukenden 2
95 Ninja Ryukenden 3
96 Ninja Turtles 2
97 Ninja Turtles 3
98 Noah's Ark
99 Nuts & Milk
100 Othello
101 Over Horizon
102 Parodius
103 Penguin Kun Wars
104 Pinball
105 Pooyan
106 Popeye
107 Power Blade
108 Pro Wrestling
109 Project Doom
110 Rackets & Rivals
111 Road Fighter
112 Robocop
113 Rollerblade Racer
114 Shadow Of The Ninja
115 Shatterhand
116 Side Pocket
117 Silver Surfer
118 Sky Destroyer
119 Slalom
120 Snow Bros
121 Sonson
122 Space Invaders
123 Spider Man
124 Sqoon
125 Star Force
126 Star Wars
127 Star Wars 2
128 Sunman
129 Super Chinese
130 Super Contra
131 Super Mario Bros
132 Super Mario Bros 2
133 Super Mario Bros 3
134 Super Xevious
135 Super Donkey Kong 2
136 Sword Master
137 Tank 1995
138 Tennis
139 Terminator
140 Tetris
141 Tetris 2
142 Time Diver Eon Man
143 Time Zone
144 Tiny Toon Adventures
145 Tom & Jerry
146 Tom & Jerry 3
147 Ufouria
148 Volguard 2
149 Warpman
150 Wolverine
151 Xevious
152 Yoshi's Cookie
153 Aero Engine
156 Bingo Zap
157 Birdie Nest
163 Insect Chase
164 Last Cabra
166 Motor Rally
168 Ocean Quest
171 Pinball Track
175 Runner Car
176 Spin Ball
"""), "The numbers are the ones in the console's menu. The other games are missing from the known dump.", numbered = false)
        "doraphon" -> Entry(lines("""
Ice Cream Truck
Noisy Forest
Find the Drums
Leading the Drum Parade
Troll Bridge
Going Bananas!
Star Catching
Swiper, No Swiping!
Amusement Park Gate
Fix the Roller Coaster
"""), "QUICK PLAY lists them; the adventure goes through them in order.", numbered = false)
        "dphh8213" -> Entry(lines("""
KING BOXING
RISKER
ANGRY PIGS
ZUMA
NS-SHAFT
SHOOTING ZOMBIES
2012
TETRIS
MONTEZUMA
COLOR BALLS
THE WALL
SEA WOLF
BOX
RISK KING
STONE
NS-TOWER
SUDOKU
SHOOT BALLS
RECEIVE APPLES
TIC TAC TOE
"""), "")
        "dphh8630" -> Entry(lines("""
CS-FIRE
MATCH STICK MAN
GANG TIE III
RACING CAR
ANGRY CHICKEN II
ANGRY ANIMALS
THE AGENT
RISK-KING
RAIDEN
PI WANG
CAYMAN WASHING
MELONS BOWLING
FRUIT KNIGHT
SKY WAR
MONTEZUMA
COUPLE PLANTS
GANG NAM STYLE
NS-SHAFT
ANGRY CHICKEN
SAVE BEARS
MONKEY RUNNING
RISKER
CAT AND MOUSE
FROG JUMP
FLYING BULLET
ELUDE BALLS
AERONAVAL WAR
HAMMER CHICKEN
JUMPING PANDA
FREE ME
CROSS RIVER
JUMPING FROG
GIVE ME WATER
SHOOT BIRDS
SNOW BALL
MONTEZUMA II
SAME BIRDS
THE WALL
DISAPPEAR BOXES
SHOOT PENGUINS
PORTER
FLYING DISK
AIR-RAID WARDEN
AIR WAR
BASTION
WALL BALL
GREEDY SNAKE
DISAPPEAR BIRDS
TETRIS
CHAIN REACTION
COLOR BALLS
RECEIVE EGGS
BAGGAGE CLAIM
BEER WAITRESS
AIRDROP
CLEAR MAP
CAR PARKING
SHOOT BALLS
SHOOT HEXAPOD
RECEIVE APPLES
BLOXORZ
CONNECT FOUR
MIRROR GAME
TAXIS
BRIGHT STONE
TOXOPHILY
GUESS PLANTS
BOX
DANCER TRACE
SWEEP MINE
SUDOKU
TIC TAC TOE
MAGIC BALL
BEAT PIG
MISSING ANIMAL
RECEIVE GIFT
NS-TOWER
CATCH CHICKEN
MAGIC PIC
DIFFERENCE
BOLDLY EGG
LUCKY BOX
WISDOM HEART
SAME ANIMALS
MOUSE JUMPING
CRAZY DANCER
FIND BOMBS
GANG NAM RUN
SNOW BALL
SETTLE PUZZLE
SHOOT ZOMBIES
MOVING BALLS
SERIATION
GREEDY SNAKE II
BIRDS BOMB
DANCER ATTACK
RACING MOTOR
DESTORY BRICKS
FRUIT SKEWER
CUBIX
BEAR VS BALD
COUPLE ANIMALS
RECEIVE FRUIT
BRICK
SHOOT FRUIT
STONE
AIRDROP
CAR PARKING
BLOXORZ
SHOOT BALLS
BEER WAITRESS
CLEAR MAP
SHOOT HEXAPOD
RECEIVE APPLES
AIR WAR
CONNECT FOUR
MIRROR GAME
TAXIS
BRIGHT STONE
TOXOPHILY
SETTLE PUZZLE
GUESS PLANTS
BOX
DANCER TRACE
SWEEP MINE
SUDOKU
TIC TAC TOE
MAGIC BALL
BEAT PIG
MISSING ANIMAL
RECEIVE GIFT
NS-TOWER
CATCH CHICKEN
MAGIC PIC
DIFFERENCE
BOLDLY EGG
LUCKY BOX
WISDOM HEART
SAME ANIMALS
MOUSE JUMPING
PORTER
CRAZY DANCER
FIND BOMBS
GANG NAM RUN
SNOW BALL
SHOOT ZOMBIES
MOVING BALLS
SERIATION
GREEDY SNAKE II
CUBIX
BEAR VS BALD
COUPLE ANIMALS
SHOOT BIRDS
DESTORY BRICKS
STONE
RECEIVE FRUIT
BRICK
SHOOT FRUIT
FRUIT SKEWER
BIRDS BOMB
RACING MOTOR
GANG TIE III
FRUIT KNIGHT
MATCH STICK MAN
RAIDEN
ANGRY CHICKEN II
ANGRY ANIMALS
THE AGENT
CS-FIRE
RISK-KING
MELONS BOWLING
PI WANG
CAYMAN WASHING
GANG NAM STYLE
RISKER
ANGRY CHICKEN
SAVE BEARS
COUPLE PLANTS
AERONAVAL WAR
SKY WAR
BASTION
WALL BALL
GREEDY SNAKE
DISAPPEAR BIRDS
COLOR BALLS
TETRIS
CHAIN REACTION
RECEIVE EGGS
BAGGAGE CLAIM
FLYING DISK
NS-SHAFT
SHOOT PENGUINS
DISAPPEAR BOXES
THE WALL
MONTEZUMA II
RACING CAR
MONTEZUMA
AIR-RAID WARDEN
SUDOKU
FROG JUMP
CAT AND MOUSE
FLYING BULLET
ELUDE BALLS
BOX
HAMMER CHICKEN
JUMPING PANDA
FREE ME
CROSS RIVER
JUMPING FROG
GIVE ME WATER
DANCER ATTACK
SNOW BALL
SAME BIRDS
MONKEY RUNNING
LUCKY BOX
TAXIS
CRAZY DANCER
FIND BOMBS
GANG NAM RUN
SNOW BALL
SETTLE PUZZLE
SHOOT ZOMBIES
MOVING BALLS
SERIATION
STONE
CUBIX
BRIGHT STONE
TOXOPHILY
GUESS PLANTS
AIRDROP
"""), "The menu repeats many of its games further down.")
        "dphh8633" -> Entry(lines("""
KING BOXING
CS-FIRE
RISK-KING
TANK WAR
F1-2019
THE AGENT
WARS OF ISLANDS
ZUMA
SLALOM
ANGRY CHICKEN
COUPLE PLANTS
MONTEZUMA
FEEDING FRENZY
ICE AND FIRE
MOTOR
GRAVITY BOY
NO ONE DIE
CIRCUS CHARLIE
DOMAIN WAR
BRIGHT STONE
BAMBA
AIR-RAID WARDEN
SEICROSS
FOOTBALL
HURDLE
JUMPING PANDA
RECEIVE APPLES
GRAVITY BOY II
FLYING DISK
KILL ZOMBIES
BEAT PIG
MISSING ANIMAL
JUMPING FROG
THE WALL
RISKER
GANG NAM RUN
DIFFERENCE
APPLES JACK
ELEVATOR ACTION
PORTER
FLAPPY BIRD
CATCH CHICKEN
GANG TIE III
GREEDY SNAKE
MOUNTAIN BIKING
SCOOTER
CAYMAN WASHING
ANGRY PIGS
CRAZY DANCER
GUESS PLANTS
TIC TAC TOE
DESTORY BRICKS
OTM BIT MONSTER
MAGIC PIC
MONKEY RUN
BEAR VS BALD
WALL BALL
NS-TOWER
AIR WAR
AIRDROP
THE BIRD HOME
DANCER TRACE
ELIMINATE
SHOOT BALLS
ANGRY CHICKEN II
EATTING BALLS
NS-SHAFT
DIFFERENCE II
DANCER ATTACK
MONTEZUMA II
ANGRY PLANTS
STONE
COLOR BALLS
BOX
CUBIX
TETRIS
SUDOKU
CLEAR MAP
TANK ATTACK
CAT AND MOUSE
TOUPPER
PARACHUTE
BLOCK BLOCK
ON ALL SIDES
FRUIT SKEWER
BLOXORZ
CONNECT FOUR
KARTRIDER
MARS MISSION
RACING MOTOR
DISAPPEAR BIRDS
COUPLE ANIMALS
RESOURCE WAR
DUCK THIEF
TOM VS JARRY
FROG JUMP
LUCKY BOX
WISDOM HEART
CHAIN REACTION
IMPOSSIBLE
BOMB SWEEPER
MONKEY JUMP
GREEDY JARRY
MAGIC STONE
ROBOT ROUNDUP
GROUNDER
BLOBS
FLYING BULLET II
RECEIVE GIFT
SHOOT HEXAPOD
SAME BIRDS
BASKETBALL
MUSHROOM BALL
SETTLE PUZZLE
SAVE BEARS
AIR FIGHT
DRAGON
HAMMER CHICKEN
SERIATION
CROSS RIVER
SWEEP MINE
MOUSE JUMPING
RABBIT ROUNDUP
KARO
GIVE ME WATER
JUMPING OVER
TANK ATTACK II
MUSHROOM ARRAY
TINY THIEF
FLIP THE SQUIRREL
TOLOWER
HONEY MARY
ELIMINATE II
NUMBER TAXIS
EATTING WORMS
SAME ANIMALS
BIRDS BOMB
RACING CAR
GREEDY BOIES
LINK LINK
WOLF VS RABBIT
BOLDLY EGG
CARTOON ARRAY
BEWARE CROSS
FROG JUMP II
FIND BOMBS
TOXOPHILY
BOMB CHICKEN
BRAVERY BIRD
ELUDE BALLS
HUNGER FROG
GREEDY SNAKE II
DESTROY HUBBLE
FLYING BULLET
TWIN SHOT
DINOSAUR WAR
RECEIVE EGGS
MOVING BALLS
FREE ME
RACING BOAT
FISHING
POKER GAME
DISAPPEAR BOXES
FLYING DISK
KILL ZOMBIES
CROSS RIVER
DIFFERENCE
JUMPING FROG
ELEVATOR ACTION
PORTER
CIRCUS CHARLIE
DOMAIN WAR
FLAPPY BIRD
CATCH CHICKEN
GANG TIE III
SLALOM
MOUSE JUMPING
RISKER
TINY THIEF
DIFFERENCE II
BRIGHT STONE
BAMBA
CAYMAN WASHING
GANG NAM RUN
CRAZY DANCER
GUESS PLANTS
TIC TAC TOE
HURDLE
DANCER TRACE
FLIP THE SQUIRREL
OTM BIT MONSTER
BEAR VS BALD
SCOOTER
DANCER ATTACK
NS-TOWER
MAGIC PIC
JUMPING PANDA
THE BIRD HOME
ANGRY PIGS
ELIMINATE
EATTING BALLS
ANGRY PLANTS
STONE
COLOR BALLS
BOX
CUBIX
TETRIS
NS-SHAFT
SUDOKU
TANK ATTACK
CONNECT FOUR
FEEDING FRENZY
KARTRIDER
MARS MISSION
RACING MOTOR
DISAPPEAR BIRDS
COUPLE ANIMALS
PARACHUTE
ON ALL SIDES
FRUIT SKEWER
BLOXORZ
ELIMINATE II
AIR-RAID WARDEN
SHOOT BALLS
ANGRY CHICKEN
RECEIVE APPLES
AIR WAR
AIRDROP
BIRDS BOMB
RACING CAR
WOLF VS RABBIT
BEWARE CROSS
FREE ME
WISDOM HEART
CHAIN REACTION
IMPOSSIBLE
BRAVERY BIRD
FOOTBALL
HUNGER FROG
MONKEY JUMP
ROBOT ROUNDUP
GIVE ME WATER
MUSHROOM ARRAY
ANGRY CHICKEN II
TANK ATTACK II
EATTING WORMS
WALL BALL
CAT AND MOUSE
SEICROSS
COUPLE PLANTS
RESOURCE WAR
DUCK THIEF
DESTROY HUBBLE
GROUNDER
FLYING BULLET
TWIN SHOT
CARTOON ARRAY
BASKETBALL
MUSHROOM BALL
AIR FIGHT
DRAGON
DINOSAUR WAR
APPLES JACK
ZUMA
RACING BOAT
F1-2019
FISHING
MOTOR
"""), "The menu repeats many of its games further down.")
        "dphh8661" -> Entry(lines("""
KING BOXING
CS-FIRE
RISK-KING
TANK WAR
F1-2019
THE AGENT
WARS OF ISLANDS
ZUMA
SLALOM
ANGRY CHICKEN
COUPLE PLANTS
MONTEZUMA
FEEDING FRENZY
ICE AND FIRE
MOTOR
GRAVITY BOY
NO ONE DIE
CIRCUS CHARLIE
DOMAIN WAR
BRIGHT STONE
BAMBA
AIR-RAID WARDEN
SEICROSS
FOOTBALL
HURDLE
JUMPING PANDA
RECEIVE APPLES
GRAVITY BOY II
FLYING DISK
KILL ZOMBIES
BEAT PIG
MISSING ANIMAL
JUMPING FROG
THE WALL
RISKER
GANG NAM RUN
DIFFERENCE
APPLES JACK
ELEVATOR ACTION
PORTER
FLAPPY BIRD
CATCH CHICKEN
GANG TIE III
GREEDY SNAKE
MOUNTAIN BIKING
SCOOTER
CAYMAN WASHING
ANGRY PIGS
CRAZY DANCER
GUESS PLANTS
TIC TAC TOE
DESTORY BRICKS
OTM BIT MONSTER
MAGIC PIC
MONKEY RUN
BEAR VS BALD
WALL BALL
NS-TOWER
AIR WAR
AIRDROP
THE BIRD HOME
DANCER TRACE
ELIMINATE
SHOOT BALLS
ANGRY CHICKEN II
EATTING BALLS
NS-SHAFT
DIFFERENCE II
DANCER ATTACK
MONTEZUMA II
ANGRY PLANTS
STONE
COLOR BALLS
BOX
CUBIX
TETRIS
SUDOKU
CLEAR MAP
TANK ATTACK
CAT AND MOUSE
TOUPPER
PARACHUTE
BLOCK BLOCK
ON ALL SIDES
FRUIT SKEWER
BLOXORZ
CONNECT FOUR
KARTRIDER
MARS MISSION
RACING MOTOR
DISAPPEAR BIRDS
COUPLE ANIMALS
RESOURCE WAR
DUCK THIEF
TOM VS JARRY
FROG JUMP
LUCKY BOX
WISDOM HEART
CHAIN REACTION
IMPOSSIBLE
BOMB SWEEPER
MONKEY JUMP
GREEDY JARRY
MAGIC STONE
ROBOT ROUNDUP
GROUNDER
BLOBS
FLYING BULLET II
RECEIVE GIFT
SHOOT HEXAPOD
SAME BIRDS
BASKETBALL
MUSHROOM BALL
SETTLE PUZZLE
SAVE BEARS
AIR FIGHT
DRAGON
HAMMER CHICKEN
SERIATION
CROSS RIVER
SWEEP MINE
MOUSE JUMPING
RABBIT ROUNDUP
KARO
GIVE ME WATER
JUMPING OVER
TANK ATTACK II
MUSHROOM ARRAY
TINY THIEF
FLIP THE SQUIRREL
TOLOWER
HONEY MARY
ELIMINATE II
NUMBER TAXIS
EATTING WORMS
SAME ANIMALS
BIRDS BOMB
RACING CAR
GREEDY BOIES
LINK LINK
WOLF VS RABBIT
BOLDLY EGG
CARTOON ARRAY
BEWARE CROSS
FROG JUMP II
FIND BOMBS
TOXOPHILY
BOMB CHICKEN
BRAVERY BIRD
ELUDE BALLS
HUNGER FROG
GREEDY SNAKE II
DESTROY HUBBLE
FLYING BULLET
TWIN SHOT
DINOSAUR WAR
RECEIVE EGGS
MOVING BALLS
FREE ME
RACING BOAT
FISHING
POKER GAME
DISAPPEAR BOXES
FLYING DISK
KILL ZOMBIES
CROSS RIVER
DIFFERENCE
JUMPING FROG
ELEVATOR ACTION
PORTER
CIRCUS CHARLIE
DOMAIN WAR
FLAPPY BIRD
CATCH CHICKEN
GANG TIE III
SLALOM
MOUSE JUMPING
RISKER
TINY THIEF
DIFFERENCE II
BRIGHT STONE
BAMBA
CAYMAN WASHING
GANG NAM RUN
CRAZY DANCER
GUESS PLANTS
TIC TAC TOE
HURDLE
DANCER TRACE
FLIP THE SQUIRREL
OTM BIT MONSTER
BEAR VS BALD
SCOOTER
DANCER ATTACK
NS-TOWER
MAGIC PIC
JUMPING PANDA
THE BIRD HOME
ANGRY PIGS
ELIMINATE
EATTING BALLS
ANGRY PLANTS
STONE
COLOR BALLS
BOX
CUBIX
TETRIS
NS-SHAFT
SUDOKU
TANK ATTACK
CONNECT FOUR
FEEDING FRENZY
KARTRIDER
MARS MISSION
RACING MOTOR
DISAPPEAR BIRDS
COUPLE ANIMALS
PARACHUTE
ON ALL SIDES
FRUIT SKEWER
BLOXORZ
ELIMINATE II
AIR-RAID WARDEN
SHOOT BALLS
ANGRY CHICKEN
RECEIVE APPLES
AIR WAR
AIRDROP
BIRDS BOMB
RACING CAR
WOLF VS RABBIT
BEWARE CROSS
FREE ME
WISDOM HEART
CHAIN REACTION
IMPOSSIBLE
BRAVERY BIRD
FOOTBALL
HUNGER FROG
MONKEY JUMP
ROBOT ROUNDUP
GIVE ME WATER
MUSHROOM ARRAY
ANGRY CHICKEN II
TANK ATTACK II
EATTING WORMS
WALL BALL
CAT AND MOUSE
SEICROSS
COUPLE PLANTS
RESOURCE WAR
DUCK THIEF
DESTROY HUBBLE
GROUNDER
FLYING BULLET
TWIN SHOT
CARTOON ARRAY
BASKETBALL
MUSHROOM BALL
AIR FIGHT
DRAGON
DINOSAUR WAR
APPLES JACK
ZUMA
RACING BOAT
F1-2019
FISHING
MOTOR
"""), "The same list as model 8633.")
        "dance555" -> Entry(lines("""
Gogo Dancing
100 Metres
Javelin
High Jump
Long Jump
110 Metres Hurdles
Triple Jump
Walking Race
Discus
"""), "", numbered = false)
        "110dance" -> Entry(lines("""
Super StepMania
# 9 in 1
Beat Shrew Mouse
Clear Store
Explosion
Fireplan
Fly Ball
Forest Gem
Mind Bender
Rally
Warehouse
"""), "The other half of the menu is the dance game, with its own list of songs.", numbered = false)
        "atgsms" -> Entry(lines("""
Sonic Chaos
Sonic Drift 2
Sonic Triple Trouble
Alex Kidd High Tech World
Alex Kidd in Miracle World
Alex Kidd II: The Lost Stars
Astro Warrior
Aztec Adventure
Baku Baku Animal
Columns
Dragon Crystal
Fantasy Zone
Global Defense
Kung Fu Kid
The Ninja
Penguin Land
Putt and Putter
Quartet
Super Columns
Snail Maze
"""), "", numbered = false)
        "atgame40" -> Entry(lines("""
Air Hockey
Black Sheep
Bomber
Bottle Taps Race
Brain Switch
Bulls and Cows
Cannon
Checker
Chess
Color Puzzle
Cross the Road
Curling 2010
Fight or Lose
Fire Fly Glow
Fish Story
Flash Memory
Formula Challenge
Hexagonos
Jack's Pea
Jewel Magic
Logic Dial
Table Magic
Mahjong
Match Eleven
Mega Brain Switch
Memory
Memory Match
Mirror Mirror
Mr Balls
Naval Power
Panic Lift
Reaction Match
Snake
Space Hunter
Spider
Sudoku Quiz
Treasure Hunt
UFO Sighting
Warehouse Keeper
Whack a Wolf
"""), "", numbered = false)
        "arcade10" -> Entry(lines("""
CS-Fire
Monkey Running
Air-Raid Warden
Air War
Greedy Snake
Wars of Islands
The Wall
Frog Jump
Seicross
Color Stone
"""), "")
        "arcade3d" -> Entry(lines("""
Bubble Blaster
Deep Storm
Dream Bubble
Final Escape
Final Round Tennis
Hero Legend
Jet Rush 2
Magic Jelly
Mr. Onion
Pinball Fish
Pool Pro
Seek the Resources
Tiger Rescue
Totally Jet
Win or Lose
"""), "", numbered = false)
        "discpal" -> Entry(lines("""
# Farm
Minnie's Eggs-Aspirating Hen House
Donald's Hectic Hay Bales
Mickey's Apple Cart
Goofy's Milk Mania
Minnie's Fruit Fiasco
Pluto's Sheep-Dog Day
# Tropical Island
Minnie's Pearls
Donald's Tugboat Adventures
Goofy's Loco-Coconuts
Mickey's Surf Adventure
Donald's Gem-boree
Pluto's Buried-Bone Treasure
"""), "", numbered = false)
        "disppal" -> Entry(lines("""
# Cinderella
Gus's Feed Sort
Fairy Godmother's Pumpkin Surprise
Susie's Buttons and Baubles
Lucifer's Ballroom Bonanza
Gus and Jaq's Cooking Chaos
Lucifer's Bountiful Beads
# The Little Mermaid
Triton's Travels
Sebastian's Sea Urchin Symphony
Flotsam and Jetsam Potion Commotion
Sebastian's Treasure Hunt
Scuttle's Thingamubobs
Flounder's Starry Night
"""), "", numbered = false)
        "dgun806" -> Entry(lines("""
Move Fun
Star Ally
Bolt Fighter
Valiant Rescue
Excel Racing
Smart Escape
Pool Pro
Zero Tiger
Bump Car
Speedy Way-X
Road Bumper
VR Racing
Built Up Road
Big Racing
GP Race
Ultra Doggy
Jewel Master
Space Castle
Last Cobra
Aero Engine
Insect Chase
Pinball Track
Birdie Nest
Bingo Zap
Spin Ball
"""), "", numbered = false)
        "dgun851" -> Entry(lines("""
Aero Engine
Bingo Zap
Birdie Nest
Bolt Fighter
Bump Car
Catch the Egg
Dart Champion
Dragon Fire
Elfland
Excel Racing
Fish Catcher
GP Race
Insect Chase
Jewel Master
Last Cabra
Motor Rally
Move Fun
Ocean Quest
Paint Master
Pinball Track
Runner Car
Sea War
Smart Escape
Space Castle
Spin Ball
Star Ally
Ultra Doggy
Valiant Rescue
Wison
Zero Tiger
"""), "", numbered = false)
        "dgun853" -> Entry(lines("""
Aero Engine
Big Racing
Bingo Zap
Birdie Nest
Bolt Fighter
Build Up Road
Bump Car
Catch the Egg
Challenge 100
Crazy Hit
Dart Champion
Dragon Fire
Dragon Poker
Dump Lorry Race
Elfland
Excel Racing
Fire Fighter
Fish Catcher
Gear Race
Golden Arrow
GP Race
Grass Cutter
Insect Chase
Jewel Master
Jumping Ball
Last Cabra
Loop Tennis
Motor Rally
Move Fun
Ocean Quest
Paint Master
Pet Shop
Pinball Track
Push the Ball
Racing Boat
Road Bumper
Runner Car
Sea War
Slot Machine
Smart Escape
Space Castle
Speedy Way-X
Spin Ball
Star Ally
Super Surfing
Truck Race
Ultra Doggy
Valiant Rescue
Wison
Zero Tiger
"""), "")
        "denv150" -> Entry(lines("""
# Action games
DEJECTILE
ZOOM
ABSCONDEE
FOREST ADVENTURE
BROTHER BALL
CLIMB
COOKIES LAYBRINTH
ESCAPEWAY
POWER ROBOT
GOLDEN BIRD
GREEDS
FAIRS TREASURE
SKY DREAMER
MOWING
NUT CRACKY
OCTOPUS
PINDABLE
SEASON GARDEN
SHREW MOUSE
SNOWBALL
RURAL GOBLIN
UNDERSEA ARENA
WILD WORM
CUB ADVENTURE
DEVILDOM DOOM
# Fighting games
JUSTICE
SUPER HERO
FOREST KID
MASKED MAN
MASKED MAN2
MASKED MAN3
ISLAND
ARENA
DARK CASTLE
# Sport games
SHOOT
SHOT PUT
DISCUS PUT
FRANTIC FISHING
VOLLEY BALL
LONGJUMP
FRANTIC MOUSE
GOAL KEEPER
HIGH JUMP
RIVER JUMP
TRIPLE JUMP
# Shoot games
AIRAL WARFARE
AETHER MISSION
AETHER CRUISER
VANGVARD
FRONTLINE GALLOP
LITTLE WITCH
SKY WING
AIM CRUISE
CONTEST
PULVERATION
FINAL BLOOD
THROUGH MAN
FLING BALL
WAR ZONE
GHOST CASTLE
ICE OCEAN
BALLOON SHOOT
MIRROR DEVIL WORD
CANNONADE
CLOSE QUARTERS
COAST GUARD
DUNE WAR
GALLAGANT
FIRST DEFENDER
FIVE DAYS
BRUBLES
VIGILANT
UTMOST WARFARE
MANIN RED
LUNARIAN
IQ CHAMPION
SEAPORT
WARRIOR
THE ARCHER
PANZER ATTACK
POLAR BAT
CRYSTAL BLAST
SUBMARINE
# Racing games
EXTREME RALLY
CIRCLE RACING
COLLIDING
SEETHING
DEFORMABLE
LIGHTNING
METRO MENIA
POLICE V S THIEF
PONG PONG
LUNATION
POBBLE
# Puzzle games
DIAMOND
MAGIC BUBBLE
BACKGAMMON
DIFFERENCE
FISHING CHALLENGE
MECCANO
ANIMAL CONTEST
CHECKERS
CHINESE CHECKERS
BLOCKS WORLD
LATTICE WINNER
BUG CATCHER
BUSY BAR
DANGER BRIDGE
FRUIT GIFT
MOVE BOX
HANG MAN
HAPPY MATCH
MAGIC JONY
POLK
TOY FACTORY
TOADINTHEHOLE
MOUSE SNARE
STAR
SPRING WORLD
MAGIC EGG
SODOKU
FISH STORY
DOMINOES
GOBLET TOWER
BURROW EXPLORER
FATED PIRATE
GATE
FRUITDISH
ASSART
WONDER BALL
AQUARIUM
ANTIQUARIUM
WATER PIPE
PIZZA BOY
LABYRINTH
HALLIHOO
ROAD WORKER
MOUSE HERO
HAMMER NAIL
POLICE DOG
HEXAPOD WAR
CANDY WORKESHOP
MUSIC MOMENT
OLD MAID
PUZZLE
TWIN CARDS
TWINFISH
RABBIT VILLAGE
REVERSI
MAD XMAS
"""), "", numbered = false)
        "dgun2500" -> Entry(lines("""
# Sports
Table Tennis
Badminton
Tennis
Bowling
Boxing
Baseball
Soccer
Golf
Basketball
# Mini 121 in 1
COMMANDO
SOCCER
CURLY MONKEY2
THUNDER MAN
VANGUARD
CHAMPION BOAT
CURLY MONKEY
IMPOSSIBLE MISSON
FISHING
KONG
BATTLE PLAN
SKY DREAMER
SKYWING
ARDENT RALLY
ZOOMING
U F O
HOMING CHICKEN
PATTERNMAKER
REPAIR URGENTLY
MERRY CHRISTMAS
METRO MENIA
SPRING JESTER
DEFIER
TOWER
IRRIGATE
JIG CHICK
HEROES MICE
HAMBURGER
AVIATOR
TOY FACTORY
SEA WOLF
EGG CONTEST
CHINESE CHECKER
KNOCK IT
IQ CHAMPION
MIKE PIG
GHOST CASTLE
FATEFUL BATTLE
CRAZY EIGHTS
FRUIT
CHECKERS
INVINCIBLE GIRL
EXPERIMENT
ABSCONDEE
UTMOST WARFARE
JUMPING KID
AMUSEMENT PARK2
FRONTAL FIRE
OCTOPUS
POLEAXE
JUMPING WEALD
PUZZLE BLOCKS
RABBIT VILLAGE
AGILE MICE
SWING
BALLOON LABYRINTH
GREEDY
GALLAGANT
CONTEST
WARRIOR
UNWONTED SPACE
ALONE
KNOCKING
SNOW BALL
GIRL
HUNTER ALONE
MAN IN RED
LITTLE WITCH
LUNATION
MAGIC POND
TWIN CARDS
ARCHERY
ICARIAN
CRYSTAL
RUN110M HUNDLES
HARBOR
BUBBLES
EARTH FIGHTER
TWIN FISH
SEAPORT
SHOOT
SHOT PUT
SHARK
TELE PORT
GOLDEN BIRD
HAPPY MATCH
ISLAND
TRANSFORM
PULVERATION
DEJECTILE
SPACE DESTROYER
SPACE BASE
FATED PIRATE
BLOCKS WORLD
WATER PIPE
CLIMBING
SPRING WORLD
POLICE VS THIEF
BROTHER BALL
FLING BALL
NUT CRACKY
VIGILANT
MAGIC EGG
PONG PONG
LIGHTNING
AQUARIUM
FRANTIC MOUSE
DUNE WAR
DEVILDOM DOOM
BURROW EXPLORER
ARENA
CUB ADVENTURE
MOVE BOX
COAST GUARD
DEPTH BOMB
WARRIOR
GOAL KEEPER
LAST MAN STANDING
AIM CRUISE
GHOST COLLECTOR
ANGEL
"""), "The sports are picked with left and right; the last picture opens the list of 121.", numbered = false)
        "dgun2561" -> Entry(lines("""
# i Fun
Mr. Runner
Money Go!
Bomb Hero
Fruit Killer
Bubble Master
Sprint
Swing Fall
Skytrooper War
Final Ninja
Dodgeman
Kitchen War
Ghost Buster
Hamster Fighter
Ping Pong
Boxing
# Action
War of Mummy
Bird Hunter
North Salvation
Fire Fighter
Mr.Onion
Pop Ball
Hero Legend
Final Escape
Delivery Man
Homeland Defence
Climbing Challenge
Code Eagle
Dangerous Zone
Balloon Man
Football Kid
Baby Arms
Ball Clash
Paint Master
Bubble Hero
Explorer
# Arcade
Ball Blaster
Jewel Master
Ultra Doggy
Push the Box
Magic Ball
Hard Win
Block Out
Spring Bros
Catch the Egg
Fish Adventure
Manic Troll
Flame Beetles
Puzzle Pop
Super Rabbit
Go Soccer
Fossick Underground
Smart Frog
Fruit Fall
Win or Lose
Worm Catch
Morra
Pinball Track
Down to 100
Yakyuuken
Bingo Zap
Dragon Fire
Little Plane
Magic Bubble
Mister Easter
Happy Mice
Ball Mania
Bake Pancakes
Quick Move
Grass Cutter
Farm Pinball
Monkey N Fox
Birdie Nest
Peg Sweeper
Ogreish Flower
Take a Smile
Gear Race
Road Star
Block Flying
Puzzle Park
Mr.Mosquito
Let's Go
Elfland
# Sport
Golf
Fishing
Dart
Basketball
Golden Arrow
Dart Champion
Vs Football
Mini Golf
# Shoot
Hot Racing
Space Castle
Beat the Bird
Ant & Bee
Night Wings
Skies of War
Submarine War
Hunting Madness
Sea War
Sky Mission
# Puzzle
Fruit Rotation
Fun Craw
Air Circus
Imp and Cubes
Juggle
Hide and Seek
Move Fun
Happy Farm
Pair Up
Dream Bubble
Jewel Quest
Closed Shell
Blox World
Bounce
Mystic Totem
Build up Road
Pile the Box
Brains Diamonds
Sodoku
Ball Slider
Pool Quiz
Garden Weeder
Right Spot
Find the Way
Secret Bottle
Sprouts Adventure
Firefight Bro
Flying
Lucky Lawn Mower
Garden Maze
Awake Baby
Fantastic Farm
Winlinez
Wison
Freak Number
Fish Quiz
Magic Diamond
Puzzle Quest
Happy Diamond
Crazy Hit
"""), "Pick a group with left and right, down to go in.", numbered = false)
        "dgun2953" -> Entry(lines("""
MATCHSTICK MAN
CS-FIRE
MONKEY CLIMBING
RAIDEN
GEM PUZZLE
AIR-RAID WARDEN
MONTEPUZZLE
PORTER
FLYING DISK
QUICK MASTER
AIR INVADE
WALL BALL
RECEIVE EGGS
CLEAR MAP
CAR PARKING
CROSS RIVER
RABBIT VS ICECREAM
NUMBER TAXIS
JUMPING FROG
BRIGHT STONE
TOXOPHILY
DIFFERENCE
GUESS PLANTS
NS-TOWER
RECEIVE FRUIT
CATCH CHICKEN
MAGIC PIC
LUCKY BOX
CHAIN REACTION
COUPLE PLANTS
FIGURE
RUNNING BOY
FREE ME
JUMPING PANDA
WARS OF ISLANDS
DIFFERENCE II
ELIMINATE
LINK LINK
CUBIX
BAGGAGE CLAIM
DISAPPEAR BOXES
COLOR BALLS
AIRDROP
STONE
SNOW BALL
RECEIVE APPLES
BALLOON ARROWS
TIC TAC TOE
MAGIC BALL
ELUDE BALLS
RECEIVE GIFT
BRICK
FRUIT SKEWER
SHOOT FRUIT
DESTROY BRICKS
BOLDLY EGG
FROG JUMP
WISDOM HEART
RACING CAR
SHOOT HEXAPOD
MUTATIVE MAZE
SETTLE PUZZLE
SAVE BEARS
HAMMER CHICKEN
FRUIT KNIGHT
MOVING BALLS
CARD MATCH
GEM STONE
BASKETBALL
SEA WOLF
SHOOT MONSTER
SEICROSS
WING DREAM
TANK ATTACK
ROCKET MAN
COPTER MISSION
STAR BATTLE
MAGIC STONE
DESTROY HUBBLE
DEMON WARRIOR
TANK WAR
KARTRIDER
MUSHROOM BALL
ARCHER WARS
DUCK
MARS MISSION
SLALOM
BIRDWEEK
APPLES JACK
CIRCUS CHARLIE
AIRFIGHT
MUSHROOM ARRAY
ORBS
BOX SWEEPER
CHICKEN MAZE
GREEDY BOIES
EATING WORMS
CATCHING
MOUNTAIN BIKING
FLASH MEMORY
RUNNING COOL
RESOURCE WAR
KILL ZOMBIES
IMPOSSIBLE
OUTLINE
TOUPPER
HUNGER FROG
DUCK THIEF
THEFT PUNK
FLIP THE SQUIRREL
COLONY WAR
WHERE TO GO
ON ALL SIDES
BLOBS
ROBOT ROUNDUP
DINOSAUR WAR
FOOTBALL
AFLAME PLANT
TWIN SHOT
FLYING BULLET II
MONKEY JUMP
GROUNDER
RAPID REACTION
SWEEP MINE
BRAVERY BIRD
NS-SHAFT
COLOR IMPRESS
CUTE BUNNY
JUMPING OVER
HURDLE
HONEY MARY
PARACHUTE
FROG JUMP II
WOLF VS RABBIT
BAMBA
STAMP GLASS
CROCODILE FEEDING
ARCHER MASTER
COOL BOY
BEES ATTACKING
CUBIC TOWER
FLYING HIGHER
ICE AND FIRE
WALKWAY
HORSE JUMP
BLOXORZ
AIR INTERCEPT
MONKEY RUN
ELIMINATE II
RACING MOTOR
BEAT PIG
TANK ATTACK II
CARTOON ARRAY
TOLOWER
RABBIT ROUNDUP
MEMORY CHEST
TINY THIEF
JUMPING BOY
RACING BOAT
GRAVITY BOY
"""), "")
        "exsprt48" -> Entry(lines("""
Baseball
Tennis
Table Tennis
Boxing
Soccer 11
Bowling
Billiard
Archery
Fencing
Golf
Commander
Fish War
Noshery
Catch
Tank
Bee Fight
Mouse Bang
Lawn Purge
Balloons
Snakes
Diamond
Fireman
Bomber Man
The Driver
Jazz Drum
110 Hurdles
High Jump
Long Jump
100 Meter
Javelin
Triple
Discus
Walk Race
Squares
Sudoku
Add Em Up
Kakuro
Boxes
Solicard
CN Chess
Poker
Motor Storm
Speed Race
Street Race
Western
Guard Farm
Police
Shooter
"""), "In the order of its ring: ball sports, arcade, music, athletics, brain, racing and hunting.", numbered = false)
        "fccomp88" -> Entry(lines("""
Sky Zone
Whale
Fairy
Aether Base
Final Fighter
Butterfly
Interstellar
Pipe Link
Difference Picture
Corsair
Fruit Tree
One By One
Devildom Doom
Anglerfish
Transmission
Adventurer
Aether Captor
Super Mehica
Cool Baby
Kicking Now
Hen & Sons
Bugs
Gem Game
Goal Keeper
Mathsort
Box World
Cub Adventure
Hobbs Voyage
Season Garden
Bear Vs Thief
Scuba Hunt
Afoul
Bubbles Puzzle
High Tower
Skateboard Kid
Revenge Of The Flyer
Beach Ball
Ellipsoid
Ice Cap
Goblet Tower
Assart
Bomb King
Bug's War
Dinosaur
Dune War
Eggs
Fire Base
Fish War
Garden War
Ghost Palace
Magic Place
Resistant
Robot
Shrew Mouse
Blobman
Eidolon's Revenge
Rushing Brothers
Caper Alone
Cowpoke
The Worms
Falling Fruit
Jumping Kid
Cute Bear
Cute Fish
Slap Goblin
Aether Copter
Bomb Time
110 Hurdles
100m Dash
Shot Put
Discue Put
Javelin Throw
Long Jump
Triple Jump
High Jump
Rifle Range
Target Practice
Tor Factory
River Jump
Wild Worm
Goldne Bird
Jump Jump
Doll
Monster Ball
Clown's Mission
Cookies Labyrinth
Indreak
Road Man
"""), "")
        "f5_620" -> Entry(lines("""
ZIPPY RACE
ROADBLAS
FIRE BIRD
EXCITE BIKE
COLLIDING
ASTRO FANG SUPER MACHINE
SEETHING
SUPER MARIO BROS
VINDICATORS
DEFORMABLE
METRO MENIA
ROAD FIGHTER
CIRCLE RACING
CONTRA 24IN1
ROUTE16 TURBO
UFO RACE
EXCITE MARIO BROS
LIGHTNING
MACH RIDER
SUPER SPRINT
SUPER MARIO BROS 3
ALADDIN 3
DR MARIO
ADVENTURE ISLAND
PIN BALL
POKER
JOE AND MAC
CHIP DALE1
SPIDER MAN
SPIDER MAN 2
SPIDER MAN 3
TURTLE1
TURTLE FIGHTER
DOUBLE DRAGON
DOUBLE DRAGON4
STREET FIGHTER VI 12P
RIKI KUNIO
RIVER CITY BRAWL
HOT BLOOD SOCCER
HOT BLOOD BASKETBALL
HOT BLOOD ICE HOCKEY
WORLD CUP SOCCER
RBI BASEBALL
RBI BASEBALL2
FIFA2006
FAMILY STADIUM87
FAMILY TENNIS
TOP GOLF
SUMMER CARNIVAL 92
GUN NAC
ROAD WORKER
AETHER MISSION
FANTASY ZONE
BUBBLE BOBBLE PART2
SNOW BROS
TWIN CARDS
UNDERSEA ARENA
WARPMAN
HELLO KITTY
WIZZY
JUMPING KID
MOUSE HERO
DEVILDOM DOOM
MAD XMAS
TINY TOON
SHREW MOUSE
SEASON GARDEN
MARIO BROS
SPAR
PAC PACLAND
CONTE ENEGY
ANGRY MARIONAO
BALLOON MARIO
BOMBER MARIO
GARDEN WAR
CIRCUS MARIO
MARIO RUNNER
SMALL MARIO
MAGIC JONY
ABSCONDEE
TAG TEAM WRESTLING
KUNG FU
SUPER CHINESE
WRESTLE
YIE AR KUNG FU
URBAN CHAMPION
SPARTAN X
THE LEGEND OF KAGE
NINJA2
DOUGH BOY
HASSLE
MAKING LOVE
SEPORT GUARL
SEA WOLF
SOLDIER
BALLOON FIGHT
BATTLE CITY
BATTLE CITY2
BOMBER MAN
BOMB SWEEPER
JOUST
KARATEKA
MARS
PANZER ATTACK
MILLIPEDE
PATHWAY
POPEYE
POPEYE J
HEXAPOD
HEXAPOD WAR
HIT MOUSE
ICE CLIMBER
SILENT HUNTER
JAVELIN
ICE HOCKEY
100M DUSH
10 YARD FIGHT
TENNIS
SHOT PUT
HYPER OLYMPIC
HYPER SPORTS
LONG JUMP
BACKSTROKE
BADMINTON
BREAST STROKE
DISCUS PUT
GOLF
SOCCER
BASE BALL
1942
AETHER CRUISER
AIM CRUISE
AIR ALERT
LITTLE WITCH
AIRWAY
EXED EXES
GALAGA
GALAGA PLUS
GALAXIAN
FINAL BLOOD
GALG
GEIMOS
AETHER KAVASS
STAR
STAR FIGHTER
STAR GATE
SKY DESTROYER
SKY INVADER
TANK A1990
GALLAGANT
SPACE INVADERS
MARIO IN SPACE
GRADIRS
NIGHT ARROW
DEFENGDER2
FIVE DAYS
FORMATION Z
TWIN BEE
XEVIOUS
LEVIN ACTION
MACROSS
FRONT LINE
FIRE BASE
FIRST DEFENDER
SKY KID
EXERION
GOODHAND
ANIMAL CONTEST
ARKANOID
ASTRO ROBO SASA
BALLOON SHOOT
BALTRON
DADA
THE FARMER
TOY STORY
BLINKS
BLINK ULTRA HARD
DEJECTILE
DESTROY
DRAGON
DUCK
EGG CONTEST
ELEVATOR ACTION
GOLDEN BIRD
GREEDS
HAMMER AND NAIL
HAPPY MATCH
ICE OCEAN
IGO MEIKAN
IGO SHINAN
ISLAND
TETRIS
LADANGEL
LATTICE WINNER
CUTE FISH
LOT LOT
LUCKY BALL
THE CHRISTMAS QUEST
RURAL GOBLIN
MAGIC EGG
MAGIC MATHE MATIC
MAGMAX
MASKED MAN
MECCANO
OBAKE NO Q TAROU
ONYANKO TOWN
OTHELLO
PACHI COM
PAC LAND
PONG PONG
PORTER
POWER ROBOT
PRO WRESTLING
PULVERATION
RABBIT VILLAGE
RIVER JUMP
AETHER
SCORING
SEAMAID
SEICROSS
SLALOM
SODOKU
SON SON
SPELUNKER
SALVER
SPY VS SPY
SQOON
SQUEE
TELETUBBIES
STAR LUSTER
SUBMARINE
WAR ZONE
WATER PIPE
WILD WORM
WONDER BALL
WRECKING CREW
4 MAHJONG
AIMLESS
ANTARCTIC ADVENTURE
ANTIQUARIUM
AQUARIUM
ARABIAN
ARCHERY
ARENA
ASSART
AWFUL RUSHING
BEANKIDS
BINARY LAND
BIRD WEEK
BLACK WHITE CHESS
BLOCK PUZZLE
BOUNCE
BOX WORLD
BRUSH ROLLER
BUBBLE
BUBBLES
BURGER TIME
BURROW EXPLORER
CANNONADE
CHAKN POP
CIRCUS CHARLIE
CITY CONNECTION
CKAAAN18
CLOSE QUARTERS
CLU CLU LAND
FIVE CHESS
FRANTIC MOUSE
FRUIT DISH
GLAXY PATROL
GATE
GLOMMY CHESS
GOAL KEEPER
GOBLET TOWER
GOMOKU
HALLIHOO
HELICOPTER
JEWELRY
LABYRINTH
LINK
LODE RUNNER2
LUNAR BALL
LUNARIAN
LUNAR POOL
LUNATION
MAD XMANS
MAGIC BUBBLE
MAHJONG
MALUEX
"""), "The list goes on to 620, but these 288 are what it holds: the rest are the same again.")
        "fcpocket" -> Entry(lines("""
472 list, 1. SUPER CONTRA24IN1
472 list, 2. SUPER MARIO BROS3
472 list, 3. MIGHTY FINAL FIGHT
472 list, 4. SONIC
472 list, 5. JACKAL
472 list, 6. CONTRA12IN1
472 list, 7. NINJA GAIDEN2
472 list, 8. 8 EYES
472 list, 9. ALIEN3
472 list, 10. BAT  TERY
472 list, 11. BLUES BROTHERS
472 list, 12. ROCKMAN
472 list, 13. BIONIC COMMANDO
472 list, 14. BUBBLE BOBBLE
472 list, 15. KIRBY S ADVENTURE
472 list, 16. ANGRY BIRD
472 list, 17. ANGRY BIRDS3
472 list, 18. FISH WAR
472 list, 19. SNOW BROS
472 list, 20. RUSH N ATTACK
472 list, 21. GUN NAC
472 list, 22. TURTLE1
472 list, 23. TURTLES2
472 list, 24. TURTLES3
472 list, 25. ADVENTURE ISLAND3
472 list, 26. CROSS FIRE
472 list, 27. CHIP  DALE2
472 list, 28. KAGE
472 list, 29. TINY TOON4
472 list, 30. TINY TOON ADVENTURES
472 list, 31. HOT BLOOD BASKETBALL
472 list, 32. ABARENBOU TENGU
472 list, 33. HOT BLOOD MARCH
472 list, 34. HOT BLOOD NEW RECORD
472 list, 35. HOT BLOOD SOCCER1
472 list, 36. HOT BLOOD STORY
472 list, 37. 1944
472 list, 38. ASMIK KUNLAND
472 list, 39. PAC PACLAND
472 list, 40. DUCK TALES2
472 list, 41. COLOR A DINOSAUR
472 list, 42. CONAN
472 list, 43. CRACKOUT
472 list, 44. DICK TRACY
472 list, 45. DRAGON S LAIR
472 list, 46. DR CHAOS
472 list, 47. DR JEKYLLAND MR HYDE
472 list, 48. DUCK TALES
472 list, 49. LIFEFORCE
472 list, 50. IKARI
472 list, 51. 3D WORLD RUNNER
472 list, 52. METAL GEAR
472 list, 53. DOUBLE DRAGON3
472 list, 54. AKUMAJOU DRACULA
472 list, 55. AIGIINA NO YOGEN
472 list, 56. ALFRED CHICKEN
472 list, 57. FLYING HERO
472 list, 58. THE ULTIMATE GAMEON
472 list, 59. FUN HOUSE
472 list, 60. GARFIELD
472 list, 61. GAUNTLET
472 list, 62. GEKITOTSU YON KU BATT
472 list, 63. GHOSTS N GOBLINS
472 list, 64. GILLIGAN S ISLAND
472 list, 65. GOONIES2
472 list, 66. GUN SMOKE
472 list, 67. HANANO STAR KAIDOU
472 list, 68. HELLO KITTY WORLD
472 list, 69. HIGEMARU MAKAIJIMA
472 list, 70. HINO TORI
472 list, 71. HYPER SOCCER
472 list, 72. TRANSMISSION
472 list, 73. KYUU TIGER
472 list, 74. KICK MASTER
472 list, 75. FIRE BIRD
472 list, 76. KRION CONQUEST
472 list, 77. LUPIN SANSEI
472 list, 78. MAJOU DENSETSU 2
472 list, 79. MAPPY LAND
472 list, 80. MARIO  YOSHI
472 list, 81. ADVENTUREIN2100
472 list, 82. MOTTOMO ABUNAI DEKA
472 list, 83. NANGOKU SPY VS SPY
472 list, 84. NINJA AKAKAGE
472 list, 85. NINJA KUN ASHURA NO S
472 list, 86. GREAT ADVENTURE
472 list, 87. RAMPAGE
472 list, 88. SMASH TV
472 list, 89. SPELUNKER2
472 list, 90. SUPER XEVIOUS
472 list, 91. THE CHESSMASTER
472 list, 92. NEW ZEALAND STORY
472 list, 93. WAGAN LAND
472 list, 94. WAYNE GRETZKY HOCKEY
472 list, 95. WOODY POKO
472 list, 96. YOSHI S COOKIE
472 list, 97. TERMINATOR2
472 list, 98. TERRA CRESTA
472 list, 99. THE MONEY GAME
472 list, 100. THUNDERCADE
472 list, 101. TIMESOF LORE
472 list, 102. TACTFUL
472 list, 103. TOTALRECALL
472 list, 104. TOUCH DOWN FEVER
472 list, 105. TROG
472 list, 106. TWIN EAGLE
472 list, 107. WIT S
472 list, 108. XENOPHOBE
472 list, 109. XEXYZ
472 list, 110. X MEN
472 list, 111. ZANAC
472 list, 112. BUGS BUNNY CRAZY CAS
472 list, 113. CHU DA D
472 list, 114. RING KING
472 list, 115. DICE
472 list, 116. SPIDER MAN
472 list, 117. SPLASH BOMB
472 list, 118. SUKEBAN DEKA3
472 list, 119. THE FARMER
472 list, 120. SUPER GLOVE BALL
472 list, 121. BOUNCE
472 list, 122. SUPER STAR FORCE
472 list, 123. TATAKAI NO BANKA
472 list, 124. WORLD CUP SOCCER
472 list, 125. 1942
472 list, 126. 1943
472 list, 127. 80 DAYS
472 list, 128. ADVENTURE ISLAND
472 list, 129. ARKISTA S RING
472 list, 130. ASTRO ROBO SASA
472 list, 131. SURFACE FIRE
472 list, 132. CORRIDOR
472 list, 133. BABELNO TOU
472 list, 134. BACKTOTHE FUTURE
472 list, 135. BADMINTON
472 list, 136. BALTRON
472 list, 137. BANANA
472 list, 138. BANDAI GOLF
472 list, 139. ADVENTURES OF LOLO
472 list, 140. ADVENTURES OF LOLO2
472 list, 141. ALADDIN3
472 list, 142. ALIEN ASYLUM
472 list, 143. ALPHA MISSION
472 list, 144. ARGUS
472 list, 145. ARKANOID
472 list, 146. BATTLESHIP
472 list, 147. BATTLE TANK
472 list, 148. BINGO75
472 list, 149. CYBERBALL
472 list, 150. BEANKIDS
472 list, 151. BOULDER DASH
472 list, 152. BUGGY POPPER
472 list, 153. JUMPING KID
472 list, 154. BURAI FIGHTER
472 list, 155. B WINGS
472 list, 156. CADILLAC
472 list, 157. CARD CAPTOR SAKURA
472 list, 158. CASTLE EXCELLENT
472 list, 159. CASTLEQUEST
472 list, 160. CHALLENGER
472 list, 161. CHAMPIONSHIP BOWLING
472 list, 162. CHINESE CHESS
472 list, 163. CHITEI TANKEN
472 list, 164. CHOPLIFTER
472 list, 165. CHUBBY CHERUB
472 list, 166. COLORFUL DRAGON
472 list, 167. COSMO GENESIS
472 list, 168. DEBLOCK
472 list, 169. DESTINATION EARTHSTA
472 list, 170. FIFA 2004
472 list, 171. DONKEY KONG CLASSICS
472 list, 172. DORAE BOMB
472 list, 173. DOUGH BOY
472 list, 174. DR MARIO
472 list, 175. DROP ZONE
472 list, 176. DUCK
472 list, 177. DYNAMITE BOWL
472 list, 178. EGYPT
472 list, 179. ELEVATOR ACTION
472 list, 180. EXED EXES
472 list, 181. FIRE DRAGON
472 list, 182. MASKED MAN
472 list, 183. FLAPPY
472 list, 184. FLIPULL
472 list, 185. FRIDAYTHE13TH
472 list, 186. GALG
472 list, 187. GEIMOS
472 list, 188. GHOSTBUSTERS
472 list, 189. GIABBIT
472 list, 190. GOONIES
472 list, 191. GRADIRS
472 list, 192. GRADIUS
472 list, 193. GYRODINE
472 list, 194. PENTA BASE
472 list, 195. GYRUSS
472 list, 196. HARRY POTTER
472 list, 197. HASSLE
472 list, 198. HELLO KITTY
472 list, 199. HOKUTONO KEN
472 list, 200. HYDLIDE
472 list, 201. I CAN REMEMBER
472 list, 202. ICE HOCKEY
472 list, 203. ICE OCEAN
472 list, 204. IDOLSHISENMAHJANG
472 list, 205. LITTLE WITCH
472 list, 206. KARATE CHAMP
472 list, 207. KEROPPI NO DAIBOUKEN
472 list, 208. KINGS KNIGHT
472 list, 209. KINGSOFTHE BEACH
472 list, 210. RESISTANT
472 list, 211. TWIN BOAR
472 list, 212. LOT LOT
472 list, 213. MACH RIDER
472 list, 214. MAGIC MATHE MATIC
472 list, 215. MAGMAX
472 list, 216. MAJOR LEAGUE BASEBAL
472 list, 217. MEIKUN
472 list, 218. METAL FIGHTER
472 list, 219. METRO CROSS
472 list, 220. MICKEY MOUSE
472 list, 221. PATHWAY
472 list, 222. DEJECTILE
472 list, 223. GOLDEN BIRD
472 list, 224. MONSTER TRUCK RALLY
472 list, 225. MS PAC MAN
472 list, 226. MUSASHI NO KEN
472 list, 227. MYSTERY QUEST
472 list, 228. NINJA2
472 list, 229. OBAKE NO Q TAROU
472 list, 230. ONYANKO TOWN
472 list, 231. OTHELLO
472 list, 232. PACHI COM
472 list, 233. PERFECT FIT
472 list, 234. PIPE DREAM
472 list, 235. PORTER
472 list, 236. POWER SOCCER
472 list, 237. PRO WRESTLING
472 list, 238. PUZZNIC
472 list, 239. QBERT
472 list, 240. QUARTERBACK
472 list, 241. PAC LAND
472 list, 242. PALAMEDES
472 list, 243. PALAMEDES2
472 list, 244. PAPERBOY
472 list, 245. PEEPAR TIME
472 list, 246. PENGUIN KUN WARS
472 list, 247. QUARTH
472 list, 248. R C PRO AM
472 list, 249. ROUTE16 TURBO
472 list, 250. SANSUU3 NEN
472 list, 251. SEICROSS
472 list, 252. MARS
472 list, 253. SEMERUMO
472 list, 254. SESAME STREET ABC
472 list, 255. SOLOMON S KEY
472 list, 256. SON SON
472 list, 257. SPACE HUNTER
472 list, 258. SPARTAN X
472 list, 259. SPELUNKER
472 list, 260. SPY HUNTER
472 list, 261. SPY VS SPY
472 list, 262. SKY KID
472 list, 263. SLALOM
472 list, 264. SNAKE RATTLE N ROLL
472 list, 265. SOAP PANIC
472 list, 266. SOCCER
472 list, 267. SOLAR WARS
472 list, 268. SQOON
472 list, 269. STAR LUSTER
472 list, 270. STAR SOLDIER
472 list, 271. SUPER CHINESE
472 list, 272. SUPER MARIO BROS
472 list, 273. STRAFE
472 list, 274. SUPER X WING
472 list, 275. TC SURF DESIGN
472 list, 276. TETRIS
472 list, 277. TETRIS2
472 list, 278. THE LAST STAR FIGHTE
472 list, 279. THE LEGEND OF KAGE
472 list, 280. THE NEWHUMAN
472 list, 281. THE PENGUIN SEAL
472 list, 282. THEXDER
472 list, 283. TIGER HELI
472 list, 284. TOWEROF DRUAGA
472 list, 285. TRACK FIELD
472 list, 286. TRANSFORMERS
472 list, 287. TWIN BEE
472 list, 288. VALKYRIE NO BOUKEN
472 list, 289. VOLGUARD2
472 list, 290. VOLLEYBALL
472 list, 291. WEDDING BELL
472 list, 292. WISDOM BOY
472 list, 293. ANTARCTIC ADVENTURE
472 list, 294. ARABIAN
472 list, 295. BALLOON FIGHT
472 list, 296. BASEBALL
472 list, 297. BATTLE CITY
472 list, 298. BATTLE CITY2
472 list, 299. BINARY LAND
472 list, 300. BIRD WEEK
472 list, 301. SKY INVADER
472 list, 302. WRECKING CREW
472 list, 303. XEVIOUS
472 list, 304. 10 YARD FIGHT
472 list, 305. 4 MAHJONG
472 list, 306. BLACK WHITE CHESS
472 list, 307. BLOCK PUZZLE
472 list, 308. BOMBER MAN
472 list, 309. BOMB SWEEPER
472 list, 310. BOX WORLD
472 list, 311. BRUSH ROLLER
472 list, 312. WARRIOR
472 list, 313. FALLING
472 list, 314. CHACK N POP
472 list, 315. CIRCUS CHARLIE
472 list, 316. CITY CONNECTION
472 list, 317. CLU CLU LAND
472 list, 318. COAST GUARD
472 list, 319. CUB ADVENTURE
472 list, 320. DEFENDER2
472 list, 321. DEFLOWER
472 list, 322. DEPTH BOMB
472 list, 323. DEVILDOM DOOM
472 list, 324. DEVIL WORLD
472 list, 325. DIG DUG
472 list, 326. DONKEY KONG
472 list, 327. DONKEY KONG3
472 list, 328. DONKEY KONG JR
472 list, 329. DONKEY KONG JR MATH
472 list, 330. DOOR DOOR
472 list, 331. DORA BROS
472 list, 332. EXCITEBIKE
472 list, 333. EXERION
472 list, 334. F1 RACE
472 list, 335. FIELD COMBAT
472 list, 336. FORMATION Z
472 list, 337. FRONT LINE
472 list, 338. GALAGA
472 list, 339. GALAXIAN
472 list, 340. GLOMMY CHESS
472 list, 341. GOLF
472 list, 342. IKKI
472 list, 343. IQ CHAMPION
472 list, 344. JEWELRY
472 list, 345. JOUST
472 list, 346. KARATEKA
472 list, 347. LEVIN ACTION
472 list, 348. LODE RUNNER
472 list, 349. LODE RUNNER2
472 list, 350. GOMOKU
472 list, 351. SHREW MOUSE
472 list, 352. HALLIHOO
472 list, 353. HELICOPTER
472 list, 354. HEXAPOD WAR
472 list, 355. HIGH JUMP
472 list, 356. HOODLE
472 list, 357. HYPER OLYMPIC
472 list, 358. HYPER SPORTS
472 list, 359. ICE CLIMBER
472 list, 360. LUNAR BALL
472 list, 361. LUNARIAN
472 list, 362. MACROSS
472 list, 363. MAHJONG
472 list, 364. MANIN RED
472 list, 365. MAPPY
472 list, 366. MARIO BROS
472 list, 367. MAZE
472 list, 368. MILLIPEDE
472 list, 369. MUSCLE
472 list, 370. NIBBLES
472 list, 371. NIGHT ARROW
472 list, 372. NINJA JAJAMARU KUN
472 list, 373. NINJA KUN
472 list, 374. NUTS MILK
472 list, 375. PAC MAN
472 list, 376. PENGUIN
472 list, 377. PINBALL
472 list, 378. POBBLE
472 list, 379. POKER
472 list, 380. POLAR BAT
472 list, 381. POOYAN
472 list, 382. POPEYE
472 list, 383. PYRAMID
472 list, 384. RAIDON BUNGELING BAY
472 list, 385. RISKER
472 list, 386. ROAD FIGHTER
472 list, 387. SEASON GARDEN
472 list, 388. SEA WAR
472 list, 389. SKY DESTROYER
472 list, 390. SMALL MARIO
472 list, 391. SPACE ET
472 list, 392. STAR FORCE
472 list, 393. STAR GATE
472 list, 394. TANK A1990
472 list, 395. TENNIS
472 list, 396. TWIN CARDS
472 list, 397. TWIN FISH
472 list, 398. UFO RACE
472 list, 399. URBAN CHAMPION
472 list, 400. WARPMAN
472 list, 401. SHOOT
472 list, 402. WRESTLE
472 list, 403. X RACING
472 list, 404. YIE AR KUNG FU
472 list, 405. ZIPPY RACE
472 list, 406. CLIMBING
472 list, 407. POWER BLADE2
472 list, 408. PRINCEOFPERSIA
472 list, 409. STREET FIGHTER 2010
472 list, 410. PUYO PUYO
472 list, 411. RALLY BIKE
472 list, 412. RAMBO
472 list, 413. ROBOCOP2
472 list, 414. ROLLERBALL
472 list, 415. ROOLAND
472 list, 416. SUPER MARIO BROS2
472 list, 417. POCKET MONSTER
472 list, 418. POW PRISONERSOF WAR
472 list, 419. RAINBOW ISLAND
472 list, 420. THE SMURFS
472 list, 421. CHESTER FIELD
472 list, 422. EGGERLAND MEIKYUUNO
472 list, 423. ERNARC NO ZAIHOU
472 list, 424. THE SECRET SCROLL
472 list, 425. AMAGON
472 list, 426. VALIS THE FANTASTIC
472 list, 427. ARGOS NO SENSHI
472 list, 428. ASTYANAX
472 list, 429. ATHENA
472 list, 430. ATTACK ANIMAL GAKUEN
472 list, 431. BAD STREET BRAWLER
472 list, 432. BATAND TERY
472 list, 433. BATMAN
472 list, 434. BATTLEOF OLYMPUS
472 list, 435. BLADESOF STEEL
472 list, 436. BOMBER KING
472 list, 437. SPACE HARRIER
472 list, 438. LEGENDARY WINGS
472 list, 439. LITTLE MERMAID
472 list, 440. LOOPZ
472 list, 441. LOST WORDOF JENNY
472 list, 442. MAGIC BLOCK
472 list, 443. MAJOU DENSETSU2
472 list, 444. SHATTER HAND
472 list, 445. MICKEY MOUSE3
472 list, 446. MOERO TWINBEE
472 list, 447. PERFECT BOWLING
472 list, 448. SAINT SEIYA
472 list, 449. FERRARI GRAND PRIX C
472 list, 450. FISTOFTHE NORTH STAR
472 list, 451. GUARDIAN LEGEND THE
472 list, 452. GUERILLA WAR
472 list, 453. HECTOR87
472 list, 454. HOKUTONO KEN2
472 list, 455. KAKEFU KUN
472 list, 456. KLASH BALL
472 list, 457. KONAMI HYPER SOCCER
472 list, 458. LABYRINTH
472 list, 459. LAYLA
472 list, 460. SAIYUUKI WORLD
472 list, 461. SECTIONZ
472 list, 462. SHANGHAI
472 list, 463. SHUFFLEPUCK CAFE
472 list, 464. SIDE POCKET
472 list, 465. AETHER MISSION
472 list, 466. CIRCLE RACING
472 list, 467. COLLIDING
472 list, 468. FANTASY ZONE
472 list, 469. FISHING CHALLENGE
472 list, 470. FOREST KID
472 list, 471. MAGIC JONY
472 list, 472. ORB3 D
128 list, 1. PACMANIA
128 list, 2. RBI BASEBALL
128 list, 3. QUEST OF KI
128 list, 4. SEETHING
128 list, 5. SKY DREAMER
128 list, 6. AIR FORTRESS
128 list, 7. TOP GOLF
128 list, 8. VINDICATORS
128 list, 9. ZOOM
128 list, 10. ABSCONDEE
128 list, 11. BUBBLE
128 list, 12. AIM CRUISE
128 list, 13. 100M DUSH
128 list, 14. AIRWOLF
128 list, 15. ANIMAL BLOCKES
128 list, 16. ANIMAL CONTEST
128 list, 17. BALLOON SHOOT
128 list, 18. BLOCKS WORLD
128 list, 19. BROTHER BALL
128 list, 20. BUG CATCHER
128 list, 21. BUSY BAR
128 list, 22. BUTTERFLY STROKE
128 list, 23. CANDY WORKESHOP
128 list, 24. CONTEST
128 list, 25. COOKIES LAYBRINTH
128 list, 26. CRYSTAL BLAST
128 list, 27. THE FIGHTING MACHINE
128 list, 28. DANGER BRIDGE
128 list, 29. DEFORMABLE
128 list, 30. DIFFERENCE
128 list, 31. EGG CONTEST
128 list, 32. ESCAPEWAY
128 list, 33. FAIRY S TREASURE
128 list, 34. FALLING BLOCKS
128 list, 35. FATED PIRATE
128 list, 36. FINAL BLOOD
128 list, 37. FISH STORY
128 list, 38. FLING BALL
128 list, 39. FREESTYLE
128 list, 40. FRUIT GIFT
128 list, 41. GHOST CASTLE
128 list, 42. GOLBY
128 list, 43. GREEDS
128 list, 44. HAMMER AND NAIL
128 list, 45. HAPPY MATCH
128 list, 46. ISLAND
128 list, 47. JUMP JUMP
128 list, 48. LATTICE WINNER
128 list, 49. LIGHTNING
128 list, 50. MAGIC EGG
128 list, 51. MECCANO
128 list, 52. MILON S SECRET CASTLE
128 list, 53. MIRROR DEVIL WORD
128 list, 54. MOAI KUN
128 list, 55. MOUSE SNARE
128 list, 56. MOWING
128 list, 57. MUSIC MOMENT
128 list, 58. NINJA3
128 list, 59. NUT CRACKY
128 list, 60. OCTOPUS
128 list, 61. PINDABLE
128 list, 62. PIZZA BOY
128 list, 63. POKER AV
128 list, 64. POLICE DOG
128 list, 65. POLICE VS THIEF
128 list, 66. POLK
128 list, 67. PONG PONG
128 list, 68. POWER ROBOT
128 list, 69. CRISIS
128 list, 70. RABBIT VILLAGE
128 list, 71. RIVER JUMP
128 list, 72. ROAD WORKER
128 list, 73. 110M HURDLES
128 list, 74. SEAPORT GUARL
128 list, 75. SEA WOLF
128 list, 76. SODOKU
128 list, 77. SUPER DYNAMIX BADMINT
128 list, 78. SPRING WORLD
128 list, 79. SUBMARINE
128 list, 80. SURFG SPORT
128 list, 81. THE SIXTH SENSE
128 list, 82. TAG TEAM PRO WRESTLIN
128 list, 83. THROUGH MAN
128 list, 84. TOAD IN THE HOLE
128 list, 85. TOY FACTORY
128 list, 86. UTMOST WARFARE
128 list, 87. VIGILANT
128 list, 88. WAR ZONE
128 list, 89. WATER PIPE
128 list, 90. WILD WORM
128 list, 91. WONDER BALL
128 list, 92. ANTIQUARIUM
128 list, 93. AQUARIUM
128 list, 94. ARCHERY
128 list, 95. ARENA
128 list, 96. ASSART
128 list, 97. BURBLES
128 list, 98. BURGER TIME
128 list, 99. BURROW EXPLORER
128 list, 100. CANNONADE
128 list, 101. CLOSE QUARTERS
128 list, 102. DIAMOND
128 list, 103. DISCUS PUT
128 list, 104. DUNE WAR
128 list, 105. FIRST DEFENDER
128 list, 106. FIVE DAYS
128 list, 107. FRANTIC MOUSE
128 list, 108. FRUITDISH
128 list, 109. GALLAGANT
128 list, 110. GATE
128 list, 111. GOAL KEEPER
128 list, 112. PANZER ATTACK
128 list, 113. POPEYE J
128 list, 114. PUZZLE
128 list, 115. RURAL GOBLIN
128 list, 116. SHOT PUT
128 list, 117. SNOWBALL
128 list, 118. STAR
128 list, 119. THE ARCHER
128 list, 120. TRIPLE JUMP
128 list, 121. UNDERSEA ARENA
128 list, 122. GOBLET TOWER
128 list, 123. JAVELIN
128 list, 124. LONG JUMP
128 list, 125. LUNATION
128 list, 126. MAD XMAS
128 list, 127. MAGIC BUBBLE
128 list, 128. MOVE BOX
"""), "The GAMES switch changes between the two lists.", numbered = false)
        "fingerd" -> Entry(lines("""
After My Heart Was Torn
Jump Up
On My Mind
Ride It
Push Ya Back Out
Rocket
Selected
City Lights
Every Morning
Icarus
Super Sonic
Moonlight Dance
Eye of the Tornado
In the groove
Party
Warp Speed
Shifter
The Splinter
White Walkers
"""), "These are its songs.", numbered = false)
        "fapocket" -> Entry(lines("""
508 list, 1. MARIO 3
508 list, 2. CONTRA 24IN1
508 list, 3. DOUBLE DRAGON02
508 list, 4. ADVENTURE 3
508 list, 5. RECCA
508 list, 6. KICKOMASTER
508 list, 7. BURCEOLEE 2
508 list, 8. STREET FIGHT12P
508 list, 9. NINJA GAIDEN 2
508 list, 10. ROBOCOP 1
508 list, 11. CONTRA FORCE
508 list, 12. DEMON HEAD
508 list, 13. NINJA BROTHERS
508 list, 14. TURTLES FIGHTER
508 list, 15. FINAL MISSION
508 list, 16. GOLDEN AXE
508 list, 17. RING KING
508 list, 18. LAST NINJA
508 list, 19. ACTION HERO
508 list, 20. JURANGER
508 list, 21. FIGHTING ROAD
508 list, 22. JUUOUKI
508 list, 23. SNOW BROS
508 list, 24. WEREWOLF
508 list, 25. ROBOCOP 3
508 list, 26. POWER RANGERS
508 list, 27. BAD DUDES
508 list, 28. BANANA PRINCE
508 list, 29. SUPER POPO
508 list, 30. QUANTUM FIGHTER
508 list, 31. JAMES BOND
508 list, 32. HOME ALONE 2
508 list, 33. FINAL FIGHT
508 list, 34. SAINT
508 list, 35. JUNGLE BOOK
508 list, 36. BLOOD RIVERCITY
508 list, 37. TOP GUN
508 list, 38. THREE EYES
508 list, 39. GUN NAC
508 list, 40. STREET FIGHT 2
508 list, 41. DODGEBALL
508 list, 42. BLOOD MARCH
508 list, 43. MAX WARRIOR
508 list, 44. MARIO 1
508 list, 45. CUP 98
508 list, 46. ROLLING THUNDER
508 list, 47. BLOOD SOCCER
508 list, 48. JURASSIC PARK
508 list, 49. ORDER RESCUING
508 list, 50. PENGUIN DREAM
508 list, 51. STREET BASKET
508 list, 52. BLOOD FIGHTER
508 list, 53. MICKEY SAFARI
508 list, 54. TURTLES
508 list, 55. RED OCT
508 list, 56. RAD GRAVITY
508 list, 57. DEAD FOX
508 list, 58. THE SIMPSONS
508 list, 59. TOTALLY RAD
508 list, 60. CONTRA 7
508 list, 61. BARBIE
508 list, 62. GUN DEC
508 list, 63. BIG D
508 list, 64. SILK WORM
508 list, 65. CAPTIN MAIJID
508 list, 66. TUOYU
508 list, 67. RACE AMERICA
508 list, 68. BUCKY O HARE
508 list, 69. TINY TOON 1
508 list, 70. DISNEY
508 list, 71. F1 HERO
508 list, 72. CRYSTAL PALACE
508 list, 73. MONSTER
508 list, 74. HOT SHIN KIROKU
508 list, 75. ZOMBIE NATION
508 list, 76. CROSS FIRE
508 list, 77. KING HM
508 list, 78. PANDA WORLD
508 list, 79. KEIBA
508 list, 80. POCKET MONSTER
508 list, 81. MAD CITY
508 list, 82. CAPTAIN AMERICA
508 list, 83. POWER BLADE
508 list, 84. ROADBLASTERS
508 list, 85. ADDAMS FAMILY 1
508 list, 86. POWER BLADE 2
508 list, 87. BLASTER MASTER
508 list, 88. HEAVY BARREL
508 list, 89. THE HULK
508 list, 90. DEFENDERS CITY
508 list, 91. ROCKING KATS
508 list, 92. NBA BASKETBALL
508 list, 93. TOM SAWYER
508 list, 94. ROBOCOP 2
508 list, 95. DOUBLE DRAGON 3
508 list, 96. ROBOCOP 4
508 list, 97. MARIO 9
508 list, 98. SILVER
508 list, 99. MARIO 14
508 list, 100. BATMAN 1
508 list, 101. SPIDER MAN
508 list, 102. PAOPAO 2
508 list, 103. INDIANA JONES
508 list, 104. ROCKY ADVEN
508 list, 105. FIRE ICE
508 list, 106. GALAXY 5
508 list, 107. KIWI KRAZE
508 list, 108. NINJA GAIDEN 3
508 list, 109. ZEN NINJA
508 list, 110. BOAT DUEL
508 list, 111. BATTLE FORMULA
508 list, 112. GOLGO 13
508 list, 113. MARIO SONIC 2
508 list, 114. HAMMERIN HARRY
508 list, 115. CHIP TO DALE 2
508 list, 116. CONCRYST
508 list, 117. BLUE CAT
508 list, 118. FERRARI
508 list, 119. PUNISHER
508 list, 120. TAITO CHASE HQ
508 list, 121. TINY TOON 2
508 list, 122. SOCCER HEN
508 list, 123. ASMIK KUN LAND
508 list, 124. SUPER MACHINE
508 list, 125. LUPIN SANSEI
508 list, 126. MORTAL COMBAT 4
508 list, 127. BUBBLE BUBBLE 2
508 list, 128. CAVEMAN GAMES
508 list, 129. CLIFFHANGER
508 list, 130. TALESPIN
508 list, 131. GREAT BOXING
508 list, 132. KICKLE CUBICLE
508 list, 133. KRION CONQUEST
508 list, 134. SPY HUNTER
508 list, 135. ALIEN
508 list, 136. WORLD CUP
508 list, 137. KAGE
508 list, 138. ADDAMS FAMILY 2
508 list, 139. TARGET RENEGADE
508 list, 140. PANIC RESTAURAN
508 list, 141. KYUUKYOKU TIGER
508 list, 142. RACKETS  RIVALS
508 list, 143. DONALD LAND
508 list, 144. DONALD DUCK
508 list, 145. SD TOTAL
508 list, 146. UFOURIA
508 list, 147. ULTRAMAN CLUB 2
508 list, 148. CHAMPIONSHIP V
508 list, 149. UTSURUN DESU
508 list, 150. WCW WRESTLING
508 list, 151. WHOMP EM
508 list, 152. WIDGET
508 list, 153. WOLVERINE
508 list, 154. WURM
508 list, 155. KARNOV
508 list, 156. ZOIDS
508 list, 157. STREET BASKET
508 list, 158. MIDDLE EAST WAR
508 list, 159. STRIKES BACK
508 list, 160. DESERT STORM
508 list, 161. TRUCK RALLY
508 list, 162. BINGO 75
508 list, 163. BUMP N JUMP
508 list, 164. DINO RIKI
508 list, 165. GHOST BUSTERS
508 list, 166. SPY HUNTER
508 list, 167. CASTLEQUEST
508 list, 168. PAPER BOY
508 list, 169. TENAGEHU TANT
508 list, 170. HYPER OLYMPIC
508 list, 171. DESERT TANK
508 list, 172. ALADDIN 3
508 list, 173. DINAMITC BOWL
508 list, 174. ADVEN ISLAND
508 list, 175. DR MARIO
508 list, 176. MICKEY MOUSE
508 list, 177. QUARTH
508 list, 178. MO YA JIN
508 list, 179. GRADIUS
508 list, 180. MYSTERY
508 list, 181. FRIDAY THE 13
508 list, 182. 634 KEN
508 list, 183. EGYPT
508 list, 184. HELLO KIDY
508 list, 185. SOLOMENS KEY
508 list, 186. FLIPULL
508 list, 187. DEBLOCK
508 list, 188. BOWLING
508 list, 189. SPACE HUNTER
508 list, 190. TRANSFORMES
508 list, 191. VALKYRIE BOUKEN
508 list, 192. CADILLAC
508 list, 193. WOTER PIP
508 list, 194. QUARTERBACK
508 list, 195. KARATE CHAMP
508 list, 196. KING KNIGHT
508 list, 197. PERFECT FIT
508 list, 198. NAGAGUTSU
508 list, 199. PUZZNIC
508 list, 200. SANRIO CARNIVAL
508 list, 201. CARNIVAL2
508 list, 202. PON PON VOLLEY
508 list, 203. SANSUU 1
508 list, 204. SANSUU 2
508 list, 205. SANSUU 4
508 list, 206. SANSUU 5
508 list, 207. SHOCKWAVE
508 list, 208. TETSUDOU OU
508 list, 209. TILES OF FATE
508 list, 210. TSUPPARI OZUMOU
508 list, 211. CYBERNOID
508 list, 212. ASO
508 list, 213. BAR GAMES
508 list, 214. BUGGY POPPER
508 list, 215. LIMA SHIN DIAN
508 list, 216. METAL FIGHTER
508 list, 217. PIPE DREAM
508 list, 218. POWER SOCCER
508 list, 219. NEW MAN
508 list, 220. BABEL
508 list, 221. SEMERUMO
508 list, 222. PALAMEDES
508 list, 223. ALPHA MISSON
508 list, 224. ARKISTAS RING
508 list, 225. SOLITAIRE
508 list, 226. BACK TO FUTURE
508 list, 227. BANANA
508 list, 228. PEBBLR BEACH
508 list, 229. BATTLESHIP
508 list, 230. MATRO CROSS
508 list, 231. BUMPJUMP
508 list, 232. CASTLE EXCELENT
508 list, 233. DASH GALAXY
508 list, 234. DROP ZONE
508 list, 235. AV POKE
508 list, 236. LOLO ADVENTURE
508 list, 237. DAIMAKYOU
508 list, 238. NOTHEN KEN
508 list, 239. NEW SPELLUNKER
508 list, 240. KUNGFU HEROES
508 list, 241. 3D PACMAN
508 list, 242. SECRET CASTLE
508 list, 243. SEIKIMA 2
508 list, 244. TINYTOON 3
508 list, 245. ROBO WARRIOR
508 list, 246. TIGER HELI
508 list, 247. TWIN EAGLE
508 list, 248. ATHLCTIE WORLD
508 list, 249. VOLLEY BALL
508 list, 250. ENGLISH
508 list, 251. GUN SMOKE
508 list, 252. NAGAREBANA ORYU
508 list, 253. Q BERT
508 list, 254. SUPER CHINESE
508 list, 255. SECTION Z
508 list, 256. COSMO GENESIS
508 list, 257. ARGUS
508 list, 258. SUDOKU
508 list, 259. GOONIES
508 list, 260. MUSICIAN
508 list, 261. SUPER X WING
508 list, 262. STAR SOLDIER
508 list, 263. SUPER BOY
508 list, 264. SANSUU 3 NEN
508 list, 265. PEEPAR TIME
508 list, 266. LEGEND OF KAGE
508 list, 267. NINJA KUN
508 list, 268. TW MAHJON
508 list, 269. BACKSTROKE
508 list, 270. FREESTYLE
508 list, 271. SUPER TANK
508 list, 272. HUNG
508 list, 273. GEIMOS
508 list, 274. HYDLIDESPECIAL
508 list, 275. STAR LUSTER
508 list, 276. EXED EXES
508 list, 277. PAC LAND
508 list, 278. THEXDER
508 list, 279. TOWER OF DRUAGA
508 list, 280. SUPER MARIO
508 list, 281. NINJA 3
508 list, 282. TWIN BEE
508 list, 283. FRONT LINE
508 list, 284. ELEVATOR
508 list, 285. SQOON
508 list, 286. SNOW SLACOM
508 list, 287. DRAGON FIRE
508 list, 288. TETRIS II
508 list, 289. 1942
508 list, 290. LOTLOT
508 list, 291. FISH WAR
508 list, 292. BOMB JACK
508 list, 293. SPELLUNKER
508 list, 294. GYRODINGE
508 list, 295. MAG MAX
508 list, 296. BWING
508 list, 297. PRO WRESTLING
508 list, 298. WRECKIN
508 list, 299. SPARTAN
508 list, 300. ARKANOID
508 list, 301. DIG DUG II
508 list, 302. SASA
508 list, 303. SONSON
508 list, 304. PONY CAT
508 list, 305. XEVOIUS
508 list, 306. SOCCER
508 list, 307. CHEALLENGER
508 list, 308. BLOB BUSTER
508 list, 309. LITTLE RED HOOD
508 list, 310. CARDCAPTOR
508 list, 311. CHUBBY CHERUB
508 list, 312. DOUGH BOY
508 list, 313. DUCK EEG
508 list, 314. FLAPPY
508 list, 315. FMG PIRATE
508 list, 316. GALG
508 list, 317. BLACK JACK
508 list, 318. GIABBIT
508 list, 319. GRADIRS
508 list, 320. BADMITON
508 list, 321. ICE HOCKEY
508 list, 322. MAGIC MATH
508 list, 323. PACHI COM
508 list, 324. PENGUIN N SEAL
508 list, 325. SHIFTER
508 list, 326. BALTRON
508 list, 327. UU WEAPON
508 list, 328. VOLGUARD
508 list, 329. NINJA HATTORI
508 list, 330. ONYANKO TOWN
508 list, 331. AUTOBOAT
508 list, 332. TOTO
508 list, 333. BOKOSUKA
508 list, 334. IGO SHINAN
508 list, 335. MACH RIDER
508 list, 336. MSPACMAN
508 list, 337. THROUGH MAN
508 list, 338. MASKED MAN
508 list, 339. MIRROR
508 list, 340. BLOCKS WORLD
508 list, 341. CHECKS
508 list, 342. CHESS
508 list, 343. CLIMBING
508 list, 344. JUMP JUMP
508 list, 345. SPRING WORLD
508 list, 346. X TERK 2
508 list, 347. BABBIT VILLACE
508 list, 348. CRYSTAL BALL
508 list, 349. BUSYBAR
508 list, 350. AIM CRUISE
508 list, 351. SQUEE
508 list, 352. CHINESE CHESS
508 list, 353. SPACE INVADERS
508 list, 354. SPY VS SPY
508 list, 355. SELCROSS
508 list, 356. JOUST
508 list, 357. ROUTE  16
508 list, 358. DARK CHESS
508 list, 359. MARIO BROS
508 list, 360. PACMAN
508 list, 361. DONGKEY KONG 1
508 list, 362. DIG DUG 1
508 list, 363. BOMBER MAN
508 list, 364. STAR GATE
508 list, 365. MAGIC JEWEL
508 list, 366. STAR FORCE
508 list, 367. GALAGA
508 list, 368. SPACE ET
508 list, 369. EXERION
508 list, 370. BINARY
508 list, 371. BURGER TIME
508 list, 372. TANK
508 list, 373. LODE RUNNERI
508 list, 374. NINJA GUIDER
508 list, 375. ANTARCTIC
508 list, 376. SKY DESTROY
508 list, 377. EXCITE BIKE
508 list, 378. BRUSHROLL
508 list, 379. ICE CLIMBER
508 list, 380. ZIPPY RACE
508 list, 381. TENNIS
508 list, 382. PINBALL
508 list, 383. LUNAR BALL
508 list, 384. POOYAN
508 list, 385. HEXAPOD
508 list, 386. WARPMAN
508 list, 387. DEVIL WORLD
508 list, 388. FORMATION Z
508 list, 389. LODE RUNNER II
508 list, 390. HELLICOPTER
508 list, 391. CITY CONECTION
508 list, 392. BASEBALL
508 list, 393. KUNG FU
508 list, 394. GOLF
508 list, 395. CLUCLU LAND
508 list, 396. URBAN CHAMPION
508 list, 397. MACROSS
508 list, 398. MILK NUTS
508 list, 399. DONKEY KONG 2
508 list, 400. BALOON FIGHTER
508 list, 401. ARABIAN
508 list, 402. MILLIPEDE
508 list, 403. FIVE CHESS
508 list, 404. COMBAT
508 list, 405. DONKEY KONG 3
508 list, 406. MAPPY
508 list, 407. POPEYE
508 list, 408. ORCHARD KAVASS
508 list, 409. GALAXIAN
508 list, 410. BIRD WEEK
508 list, 411. F1 RACE
508 list, 412. CIRCUS CHABLIE
508 list, 413. CHACKN POP
508 list, 414. ROAD FIGHT
508 list, 415. KNIGHT
508 list, 416. KARATEKA
508 list, 417. WRESTLE
508 list, 418. DOOR DOOR
508 list, 419. OTHELLO
508 list, 420. 10 YR
508 list, 421. MAHJON 2
508 list, 422. MAHJON 4
508 list, 423. NIBBLES
508 list, 424. NINJA 2
508 list, 425. ENGLISH
508 list, 426. PYRAMID
508 list, 427. WAREHN18
508 list, 428. NIGHT ARROW
508 list, 429. HYPER SPORTS
508 list, 430. SHOOT
508 list, 431. 1944
508 list, 432. DRACULE
508 list, 433. ALFRED CHICKEN
508 list, 434. BAT TERY
508 list, 435. COLOR DINOSAUR
508 list, 436. CONAN
508 list, 437. CONTRA 12IN1
508 list, 438. NINJA CRUSADER
508 list, 439. DUCK TALES
508 list, 440. DOUBLE DRIBBLE
508 list, 441. DR CHAOS
508 list, 442. DUCK TALES 2
508 list, 443. FUN HOUSE
508 list, 444. GEKITOSU BATTLE
508 list, 445. FLYING HERO
508 list, 446. GILLIGAN ISLAND
508 list, 447. GOONIES2
508 list, 448. STAR KAIDOU
508 list, 449. KITTY WORLD
508 list, 450. HIGHWAY
508 list, 451. HINO TORI
508 list, 452. HYPER SOCCER
508 list, 453. IKARI
508 list, 454. JACKAL
508 list, 455. THUNDERCADE
508 list, 456. LIFEFORCE
508 list, 457. LUPIN SANSEI
508 list, 458. MERMAID
508 list, 459. METAL GEAR
508 list, 460. NINJA CRUSADERS
508 list, 461. NORTHEN KEN
508 list, 462. PUSS N BOOTS
508 list, 463. RAINBOW
508 list, 464. ROCKMAN
508 list, 465. RUSH N ATTACK
508 list, 466. ARGOS NO SENSHI
508 list, 467. BLUES BRATHERS
508 list, 468. SIDE POCKET
508 list, 469. ZANAC
508 list, 470. ZELDA
508 list, 471. OCEAN PARK
508 list, 472. JOLLY WORLD
508 list, 473. FOREST ADVENT
508 list, 474. TREASURE LAND
508 list, 475. MIRACAL RISK
508 list, 476. TUNNEL
508 list, 477. LAST WIN
508 list, 478. ON THE MOON
508 list, 479. GIANT MARIO
508 list, 480. HAPPY MARIO
508 list, 481. HERO MARIO
508 list, 482. P P PEN
508 list, 483. COOLJOY
508 list, 484. MARIO STORY
508 list, 485. JOLLY MARIO
508 list, 486. YOANG MARIO
508 list, 487. LONG JUMP
508 list, 488. 110M HURDLES
508 list, 489. JAVELIN THROW
508 list, 490. SKEET SHOOTING
508 list, 491. TRIPLE JUMP
508 list, 492. ARCHERY
508 list, 493. HIGH JUMP
508 list, 494. ROPE GAME
508 list, 495. HORSEBACK
508 list, 496. UTIMATE VENTURE
508 list, 497. RUGGED RACE
508 list, 498. FERRAY
508 list, 499. LARRYCHAMP
508 list, 500. UNDERWATER
508 list, 501. UNDER THE ICE
508 list, 502. UNDER THE SEA
508 list, 503. MERMAID ADVEN
508 list, 504. FINAL
508 list, 505. THE OCEAN
508 list, 506. THE WOODS
508 list, 507. PIRATC SHIP
508 list, 508. THE CASTLE
130 list, 1. BIONIC TANK
130 list, 2. F22
130 list, 3. FIGHTER
130 list, 4. DOTEY CAT
130 list, 5. HAPPY ANGER
130 list, 6. SUPER MAN
130 list, 7. RAIDER
130 list, 8. SKIING
130 list, 9. WOODYSTORY
130 list, 10. X PLAN
130 list, 11. AIRIAL HERO D
130 list, 12. ANTI SARS
130 list, 13. FIRMANENT
130 list, 14. LITTLE HAG
130 list, 15. SONIC
130 list, 16. FOOT BALL
130 list, 17. ALIENIS
130 list, 18. RUSSIA TETRIS
130 list, 19. AIR ALERT
130 list, 20. MUSHROOM
130 list, 21. BATTLE
130 list, 22. BENTHAL WORLD
130 list, 23. BICYCLE
130 list, 24. WORLD CUP2000
130 list, 25. VAN 1
130 list, 26. TRUMP TANK
130 list, 27. TOAD IN
130 list, 28. TINY TOON
130 list, 29. THUNDER BIRD
130 list, 30. TENNIS
130 list, 31. TCBOY
130 list, 32. STRONG PILL
130 list, 33. SOLDIER
130 list, 34. BOAT RACE
130 list, 35. BAL TACTION
130 list, 36. BUG
130 list, 37. AIRWAY
130 list, 38. CHESS BW
130 list, 39. CONQUEROR
130 list, 40. DESTROY I
130 list, 41. DRINGLE
130 list, 42. GOOD HAND
130 list, 43. HASSL
130 list, 44. HURRY BURRY
130 list, 45. IQ CHAMPION
130 list, 46. LADANGEL
130 list, 47. LUCKY BALL
130 list, 48. MONSTER WAR
130 list, 49. OCTPUS
130 list, 50. OVER LORD
130 list, 51. PARKINOF
130 list, 52. SCORING
130 list, 53. DICE LEGENGD
130 list, 54. BOX WORLD
130 list, 55. TETRIS PIKA
130 list, 56. MOUSE
130 list, 57. SEA MAN
130 list, 58. RANCH BOY
130 list, 59. UNDERSEA
130 list, 60. PANDA
130 list, 61. AIRIAL HERO A
130 list, 62. SHOT PUT
130 list, 63. AETHER 1
130 list, 64. AETHER 2
130 list, 65. AIR UMBERLLA
130 list, 66. ATOMIC BLAST
130 list, 67. BANDITS
130 list, 68. BILLIARD
130 list, 69. BITHA
130 list, 70. BOMB
130 list, 71. BOUNCE
130 list, 72. BURROW
130 list, 73. COBRA OF SKY
130 list, 74. COMBATA
130 list, 75. CRYPT CAR
130 list, 76. CONTE ENEGY
130 list, 77. WAR OF SPACE
130 list, 78. MAZE
130 list, 79. DADA
130 list, 80. DEFENSIVE
130 list, 81. DEFLOWER
130 list, 82. DIAMOND
130 list, 83. DISCUS PUT
130 list, 84. FALLING
130 list, 85. FISH WAR NEW
130 list, 86. FLY ON CLOUD
130 list, 87. STUB GAME
130 list, 88. GOBANG
130 list, 89. GOLFER
130 list, 90. GOLGOTHA
130 list, 91. HOODLE
130 list, 92. HOTSPEED
130 list, 93. ICARIAN
130 list, 94. COINS JEWELRY
130 list, 95. LUNATION
130 list, 96. MAIZ MAID
130 list, 97. MARS
130 list, 98. MARS MAN
130 list, 99. MEMORY TEST
130 list, 100. ORCHARD KAVASS
130 list, 101. CUT FISH
130 list, 102. PATHWAY
130 list, 103. PENGUIN
130 list, 104. PUZZLE
130 list, 105. RESCUE KUCK
130 list, 106. RISKER
130 list, 107. ROUGE BRATHERS
130 list, 108. FINAL MAN
130 list, 109. SANGA CLAOUS
130 list, 110. SERWAR
130 list, 111. SHOOT
130 list, 112. SKY DESTROY NEW
130 list, 113. SPACEWAR
130 list, 114. SPACE WAR
130 list, 115. SPARING
130 list, 116. STAR
130 list, 117. SURFACE FIRE
130 list, 118. TACTFULMONKEY
130 list, 119. FUTURE TANK
130 list, 120. TELEPORT
130 list, 121. THIN ICE
130 list, 122. TNT
130 list, 123. NEW TETRIS
130 list, 124. TROOPER
130 list, 125. TWIN FISH
130 list, 126. UFO RACE
130 list, 127. WLD
130 list, 128. X RACING
130 list, 129. STAR ATTACK
130 list, 130. ROBOT
"""), "The GAMES switch picks one of its two lists.", numbered = false)
        "f3in1" -> Entry(lines("""
Football
Basketball
Soccer
"""), "The GAME switch picks one.", numbered = false)
        "dgun2573" -> Entry(lines("""
CURLY MONKEY2
CUT FRUIT
JAN KEN PUNCH
THUNDER MAN
VANGUARD
BATTLE PLAN
CHAMPION BOAT
CURLY MONKEY
ENCHANTER
SUPER HERO
AMUSEMENT PARK2
BACK GAMMON
BACK STROKE
BALLOON LABYRINTH
BREAST STROKE
BUTTERFLY STROKE
CHECKERS
CHINESE CHECKERS
CRAZY EIGHTS
DEFIER
DEFORMABLE
DISTINCTION
DOMINOES
FATEFUL BATTLE
FREESTYLE STROKE
FRONTAL FIRE
FRUIT BOXES
GALLAGANT
GREEDY
STAR
HEROES MICE
HEROES MICE2
HOMING CHICKEN
INVINCIBLE GIRL
IRRIGATE
JIG CHICK
JUMPING KID
JUMPING WEALD
KNOCKING
KNOCK IT
MAD XMAS
MAN IN RED
MERRY CHRISTMAS
MIKE PIG
MONSTER CHASER
MOTORBOAT
OCTOPUS
OUTRUN
PATTERNMAKER
POLEAXE
PONG PONG
PREY
PUPPET SHOW
REPAIR URGENTLY
REVERSI
ROAD MOUND
SLOTS
SNOW BALL
SPADES
SPEED MAN
SPRING JESTER
SWING
SYMBOL PUZZLE
TEAM STAR
TOWER
U F O
UNUSUAL SPACE
WARRIOR
WORM DREAM
ARCHERY
CARIBBEAN
CRYSTAL
DISCUS THROW
EARTH FIGHTER
FALLING
FIVE DAYS
GHOST PALACE
GIRL
HARBOR
HIGH JUMP
HUNTER ALONE
JAVELIN
LONG JUMP
LUNATION
MAGIC POND
GUARD RADISH
100M DASH
110M HURDLES
SHARK
SHOOT
SHOT PUT
SWIFT RIDER
TELEPORT
THINICE
TRIPLE JUMP
TWIN CARDS
TWIN FISH
AETHER MISSION
FISHING CHALLENGE
MAGIC JONY
SEETHING
AETHER CRUISER
AIM CRUISE
ANIMAL BLOCKS
ANIMAL CONTEST
BALLOON SHOOT
BROTHER BALL
BUG CATCHER
BUSY BAR
CANDY WORKSHOP
CLIMBING
CONTEST
COOKIES LABYRINTH
CRYSTAL BLAST
DANGER BRIDGE
DEJECTILE
DIFFERENCE
EGG CONTEST
ESCAPEWAY
FAIRY'S TREASURE
FATED PIRATE
FINAL BLOOD
FISH STORY
FLING BALL
FRUIT GIFT
GHOST CASTLE
GIN RUMMY
GO FISH
GOLDEN BIRD
HAMMER AND NAIL
HANG MAN
HAPPY MATCH
HIGHCARD
ICE OCEAN
ISLAND
JUMP JUMP
LATTICE WINNER
LIGHTNING
LITTLE WITCH
MAGIC EGG
MECCANO
METRO MANIA
MIRROR DEVIL WORD
MOUSE SNARE
MOWING
NUT CRACKY
PINDABLE
PIZZA BOY
POLICE DOG
POLICE VS THIEF
POLK
PULVERATION
RABBIT VILLAGE
ROAD WORKER
SEAMAID
SEAPORT GUARL
SEA WOLF
SOLITAIRE
DICE
SPRING WORLD
SUBMARINE
TOAD IN THE HOLE
TOY FACTORY
UTMOST WARFARE
VIGILANT
WAR ZONE
WATER PIPE
WILD WORM
WONDER BALL
ENCHANTER 2
AQUARIUM
ARENA
ASSART
BURBLES
BURROW EXPLORER
CANNONADE
CLOSE QUARTERS
COAST GUARD
CUB ADVENTURE
HALLIHOO
TACTFUL
DEVILDOM DOOM
DIAMOND
IQ CHAMPION
FRANTIC MOUSE
FREECELL
FRUITDISH
GATE
GOAL KEEPER
FISHING
STRONG PJCC
PRIMITIVE MAN
PRIMITIVE WOMAN
EXTREME RALLY
FRONTLINE GALLOP
HIGHWAY RIDER
RIVER JUMP
RACING FIGHTER
SPEED CHALLENGE
SUPER TENNIS
WONDER RABBIT
RURAL GOBLIN
HEXAPOD WAR
LUNARIAN
PANZER ATTACK
POBBLE
POLAR BAT
SEASON GARDEN
THE ARCHER
UNDERSEA ARENA
F22
ABSCONDEE
AGILE MICE
ALONE
HORSE RACING
SKY DREAMER
SKYWING
ZOOMING
FISHING
KING
"""), "")
        "dgun2869" -> Entry(lines("""
F22
RACING FIGHTER
VANGUARD
ANIMAL BLOCKES
MAGIC JONY
AERIAL WARFARE
CRYSTAL BALL
POLICE DOG
POLICE VS THIEF
PONG PONG
POWER ROBOT
PULVERATION
RABBIT VILLAGE
SEAPORT GUARL
SEA WOLF
SPACE BASE
SPRING WORLD
STAR
SUBMARINE
THROUGH MAN
TOY FACTORY
UTMOST WARFARE
VIGILANT
WAR ZONE
WATER PIPE
WILD WORM
WONDER BALL
MOVE BOX
VIDEO POKER
APPLE CHESS
FISH WAR
PUZZLE
RESISTANT
HIT MOUSE
GOAL KEEPER
GOBLET TOWER
STRONG PJCC
FRANTIC FISHING
BROTHER BALL
BLACK JACK
DANGER BRIDGE
ROAD WORKER
PIZZA BOY
TOAD IN THE HOLE
OCTOPUS SEA
TEXAS HOLD
SPADES
JUMP JUMP
BALLOON SHOOT
MUSIC MOMENT
AIRIAL HERO
METRO MENIA
CHECKERS
VOLLEYBALL
DICE
ASSART
PILLAR
HIGHCARD
TWIN FISH
ARCHERY
HIGH JUMP
JAVELIN
DISCUS PUT
SHOT PUT
SURFG SPORT
DARK CASTLE
SHOOT
UFO RACE
SLOTS
ZERO GRAVITY
X RACING
DADA
BICYCLE
HOODLE
LEVIN ACTION
CONQUEROR
SPACE WAR
TURTLES
TENNIS
MARS
FRUIT PIG
FREECELL
POWERPULL GIRL
VIOLENT
WRESTLING
SPAR
FIGHTER
SURFACE FIRE
COBRA OF SKY
BANDITS
BITHA
BOUNCE
COMBATA
AETHER
BLOB BUSTER
LUNATION
FEAR MASTER
GRADIRS
HASSLE
TUNNY
UU WEAPON
GOLD DIGGER
FUTURE TANK
GOODHAND
PANZER FLY CAR
FISHER
SKY INVADER
BILLIARD
AIRWAY
AQUARIUM
ARENA
AIR ALERT
AWFUL RUSHING
AIMLESS
BURBLES
BURROW EXPLORER
BUG'S WAR
BACCARAT
BASEBALL NEW
BUBBLE
BOXES
COAST GUARD
CUB ADVENTURE
DEPTH BOMB
DEVILDOM DOOM
DIAMOND
DUNE WAR
FIRE BASE
CONVECTION
FIVE DAYS
FRANTIC MOUSE
FRUITDISH
GALLAGANT
GARDEN WAR
GATE
HALLIHOO
HEXAPOD NEW
HEXAPOD WAR
LABYRINTH
LUNARIAN
MAD XMAS
MOTOBOAT
PANZER ATTACK
PENTA BASE
POBBLE
POLAR BAT
RURAL GOBLIN
ROBOT
SEASON GARDEN
SHREW MOUSE
SHIFT
STAR FIGHTER
STRAFE
SMALL DINOSAUR
SILENT HUNTER
THE ARCHER
TWIN CARDS
DOMINOES
WARRIOR
ABSCONDEE
AETHER CRUISER
AIM CRUISE
ANIMAL CONTEST
BUG CATCHER
BUSY BAR
CANDY WORKESHOP
CONTEST
COOKIES LAYBRINTH
CRYSTAL BLAST
DEFORMABLE
DEJECTILE
EGG CONTEST
ESCAPEWAY
FAIRS TREASURE
FATED PIRATE
FINAL BLOOD
FISH STORY
FLING BALL
FOREST ADVENTURE
FRUIT GIFT
GHOST CASTLE
GOLDEN BIRD
GREEDS
HAMMER&NAIL
HAPPY MATCH
ICE OCEAN
IQ CHAMPION
ISLAND
JUMPING KID
LIGHTNING
LITTLE WITCH
MAGIC EGG
MAN IN RED
MECCANO
MIRROR DEVIL WORD
MOUSE SNARE
MOUSE HERO
MOWING
NUT CRACKY
FISHING
PRIMITIVE MAN
SUPER HERO
BACKGAMMON
HIGHWAY RIDER
WONDER RABBIT
HEARTS
HURRY BURRY
MASKED MAN
MASKED MAN 2
RIVER JUMP
TOY BRICKS
TROUNCE
CUTE FISH
DEFENSIVE
EDACITY SNAKES
JUNGLY GUY
MEMORY TEST
PATTERNMAKER
RADISH FIELD
TACTFUL
"""), "")
        "dgun2959" -> Entry(lines("""
POLICE VS THIEF
FISHING
PRIMITIVE MAN
SUPER TENNIS
SPEED CHALLENGE
VANGUARD
EXTREME RALLY
PRIMITIVE WOMAN
MAHJONG
DIVE MAN
FRONTLINE GALLOP
F22
RACING FIGHTER
WONDER RABBIT
SEETHING
AETHER MISSION
MAGIC JONY
ATLANTIC FISHING
DEJECTILE
DIFFERENCE
FALLING BLOCKS
FATED PIRATE
FINAL SHOT
FAIRY'S TREASURE
CONTEST
DANGER BRIDGE
CRYSTAL BLAST
FLING BALL
CRAZY EIGHTS
COOKIES LABYRINTH
CLIMBING
FRUIT GIFT
WONDER BALL
GHOST CASTLE
GIN RUMMY
WATER PIPES
GO FISH
GOLDEN BIRD
ROBOT TANK
HAMMER AND NAIL
HAPPY MATCH
CANDY WORKSHOP
HIGH JUMP
ICE OCEAN
VIGILANT
ISLAND
BUG CATCHER
PLANET RACE
TOY FACTORY
TOAD IN THE HOLE
THROUGH-MAN
BROTHER BALL
AIM CRUISE
BENTHAL WORLD
BLOCKS WORLD
BICYCLE
BALLOON SHOOT
SUBMARINE
GALLAGANT
SPRING WORLD
ANIMAL CONTEST
SOLITAIRE
SEAPORT GUARL
SPADES
SEAMAID
ROAD WORKER
COWPOKE
HEARTS
ANIMAL BLOCKS
RABBIT VILLAGE
HURRY BURRY
RUDDER
BOLT ACTION
PULVERATION
AIRWAY
MOUSE HERO
MUSIC MOMENT
PATTERNMAKER
PANDA ADVENTURE
SNAFFO
POWER ROBOT
PIZZA BOY
SEAWOLF
NUT CRACKER
MOWING
MIRROR WORLD
WILD RIDER
PUZZLE
METRO MANIA
MECCANO
HIGH CARD
MAGIC EGG
LITTLE WITCH
LIGHTNING
DRINGLE
AERIAL HERO
AETHER CRUISER
JUMPING KID
JUMP JUMP
MAGIC BUBBLE
DOMINOES
CANNONADE
HEN&SONS
SILENT HUNTER
CUTE FISH
DIAMOND
PANZER ATTACK
LUNARIAN
POBBLE
POLAR BAT
SUPER PRO HOCKEY
MEMORY TEST
SCUBA HUNT
NUMBERS
PINBALL
HITTING MICES
HIT MOUSE
EDACITY SNAKES
RURAL GOBLIN
SAND SHOT
DICE
SEASON GARDEN
SKY WING
ESCAPEWAY
HOBBS VOYAGE
SKATEBOARD KID
VECTRON
RB CHESS
DRAGON RUNNING
GROT KID
THE ARCHER
MAN IN RED
AIMLESS
UNDERSEA ARENA
SKY DREAMER
STARATTACK
HALLIHOO
GOBLET TOWER
GOAL KEEPER
GATE
ANTIQUARIUM
AQUARIUM
CLOSE QUARTERS
FRUIT DISH
SEA WAR
ASSART
BURBLES
BURROW EXPLORER
DOWNHILL RACER
FREECELL
STAR
COAST GUARD
CUB ADVENTURE
HIGHWAY RIDER
LABYRINTH
FRANTIC MOUSE
CHINESE CHECKERS
PILLAR
BUBBLE
100M DASH
SALVER
FOREST KID
ROBOT
JUSTICE
OLD MAID
STRAFE
SUDOKU
ARENA
BUG'S WAR
ANGEL
ADDITION
AWFUL RUSHING
ROBOT MAZE
CRYSTAL BALL
DEFORMABLE
WILD WORM
FIREBASE
RIVER JUMP
FOREST ADVENTURE
OVER LORD
CONVECTION
IQ CHAMPION
GARDEN WAR
GREEDY
EGGS
CHECKERS
SPACE SHUTTLE
JAVELIN
FIVE DAYS
TRIPLE JUMP
BACKGAMMON
THE WORMS
BOXES
PENTA BASE
MAD XMAS
SUPER HERO
MOUSE SNARE
STRONG PILL
SODA
POWER BOAT
SMALL DINOSAUR
FUEL
PONGPONG
SNOWBALL
LUNATION
THREE COUNTRY
SUB ATTACK
DISCUS PUT
LONG JUMP
EGG CONTEST
FRANTIC FISHING
TOY BRICKS
TWIN CARDS
ZOOM
BASE
ABSCONDEE
MOVE BOX
HOT SPEED
SPACE BASE
BLOB MAN
"""), "")
        else -> null
    }

    private fun lines(s: String) = s.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
}
