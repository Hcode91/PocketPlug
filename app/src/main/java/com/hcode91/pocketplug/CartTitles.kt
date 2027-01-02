package com.hcode91.pocketplug

/** The names of the cartridges for the Atari 2600, 5200 and 7800, the Casio PV-1000, the Fairchild Channel F, the Mattel Intellivision, the Epoch Super Cassette Vision and Game Pocket Computer and the Tiger Game.com by their checksums, after MAME's lists (CC0). */
private fun titles(s: String): Map<Long, String> = s.trim().lines().associate { it.substring(0, 8).toLong(16) to it.substring(9) }

internal val a2600Titles: Map<Long, String> by lazy { titles("""
0a25900b Adventure +
95d29756 Return to Haunted House (Flashback 2)
bfd846c5 Adventure II (Flashback 2)
07bfb506 2 Pak Special: Challenge + Surfing (PAL)
e2532342 2 Pak Special: Challenge + Surfing (PAL) (alt)
c9920339 2 Pak Special: Dungeon Master + Creature Strike (PAL)
0c8c40f3 2 Pak Special: Planet Patrol + Wall-Defender (PAL)
ddbc3ed4 2 Pak Special: Dolphin + Oink (PAL)
0b8e3332 2 Pak Special: Dolphin + Pigs 'N Wolf (PAL)
38c5b48f 2 Pak Special: Hoppy + Alien Force (PAL)
00500b31 2 Pak Special: Cavern Blaster + City War (PAL)
989cd871 2 Pak Special: Space Voyage + Fire Alert (PAL)
0a05d00c 2 Pak Special: Motocross + Boom Bang (PAL)
cb78caec 2 Pak Special: Star Warrior + Frogger
58805709 3-D Tic-Tac-Toe
7322ebc6 3-D Tic-Tac-Toe (PAL)
931a0bdc 3-D Genesis (prototype)
11396d94 3-D Ghost Attack (prototype)
df48ce59 3-D Havoc (prototype)
4f405595 3-D Zapper (prototype)
eaef28ea 32 in 1 (PAL)
05438099 32 in 1 Console ROM (PAL) (prototype 19890210)
8b304851 4 in 1 - Canyon Bomber + Home Run + Night Driver + Sky Diver (prototype 19870219)
69ca1a92 4 Game in One - Rodeo Champ + Open Sesame! + Bobby is Going Home + Festival
caf86fa7 4 Game in One - Ice Hockey + Phantom UFO + Spy Vs. Spy + Cosmic Avenger
5ddf79f5 8 in 1 - Asteroids + Centipede + BattleZone + SwordQuest - EarthWorld + SwordQuest - FireWorld + RealSports Soccer + RealSports Tennis + Yars' Revenge (prototype 19920116)
74ea91dd The A-Team (prototype 19840330)
389bd695 The A-Team (prototype 19840508)
b2fd509a The A-Team (PAL) (prototype)
8cf511a4 Abre-te, Sesamo!
d01b5a1f Open, Sesame!
14cddac7 Acid Drop
896446cf Action Force (PAL)
ceddf26b Actionauts (NTSC)
3feb39b1 The Activision Decathlon
a6db4b3a Adventure
18dc23f9 Adventure (PAL)
1b8019d6 Adventures of Tron
4264eb6a Adventures on GX-12 (PAL)
b0e53814 Air Raid (PAL)
bb16539d Air Raiders
5d61b833 Air Raiders (PAL)
1fc6c0f1 Air-Sea Battle
cf7f8944 Air-Sea Battle (PAL)
25c90ce7 Airlock
b6ae31c6 Airlock (prototype)
f5feaa7b Alices Abenteuer - Lilly Adventure
3544c6d6 Lilly Adventure
6d61059f Alien (20th Century Fox)
e61021ec Alien (CCE)
c161f53b Go Go Home Monster
6e493f49 Alien's Return
b3f6d395 The Alligator People (prototype)
d1ed3112 Alpha Beam with Ernie (PAL)
27c6b897 Alpha Beam with Ernie
85f1cb08 Alpha Beam with Ernie (prototype 19831222)
1651f45e Alpha Beam with Ernie (PAL) (prototype 19830603)
8eb5bd72 Amidar
e9b05565 Amidar (PAL)
18344a20 AndroMan on the Moon (prototype)
214f0076 Angeln I
74fe8262 Angriff der Luftflotten
5cb68fe5 M.A.D.
a3ef9032 M.A.D. (PAL)
e7514705 Apples and Dolls
87a8cb8b Aquaventure (prototype)
7fa61fa0 Aquaventure
fc35704b Armor Ambush
c974c21a Armor Ambush (PAL)
1d0f7e8d Artillery Duel
1708647c Artillery Duel (PAL)
931fb27e Ases do Ar
96f8cf59 Sky Jinks
12b0056d Sky Jinks (PAL)
fe6a0630 Sky Jinks (CCE)
ab3a2b77 Assault
2e3deb79 Asterix (PAL)
b238706d Asterix (NTSC, prototype)
c9d7ec9b Taz
c7d64c94 Asteroids
e22bf19f Asteroids (PAL, rev. 06)
0a2f8288 Asteroids (PAL, older)
ffcb5e99 Asteroids (PAL, rev. 03)
32f16d22 Astro Attack
551e2144 Time Warp (PAL)
1de25331 Astroblast
d214f241 Astroblast (alt)
a1df435e Astroblast (PAL)
322fa083 Astro Chase (prototype)
7b4b7eaf Astrowar
272ae37f Atari Video Cube
c22e6a25 Atlantis (Activision)
f3ec0baf Atlantis (CCE)
92560498 Atlantis (Imagic)
85706802 Atlantis (PAL) (Imagic)
e40f6c0f Atlantis (Digitel)
193f693e Atlantis (CCE) (alt)
78c57e9f Atlantis (Dynacom)
5e5e95bd Atlantis (Dactari / Milmar)
ba5566aa Atlantis II
99ce60e6 Aufruhr im Zoo
c1da05f6 Zoo Fun
e5afda35 Autorennen (PAL)
e855273d Grand Prix
d9cd6c95 Bachelor Party
e8189eeb Bachelorette Party
e2a7ffa6 Backgammon
a3d119c6 Backgammon (PAL)
7aa79d1e Bank Heist
47d4b652 Bank Heist (PAL)
f866dbf7 Barnstorming (PAL)
4a005181 Barnstorming
281736d6 Barnstorming (CCE)
81f1e5dd Base Attack (PAL)
b248547e Baseball (PAL)
f7e88ec2 Super Challenge Baseball (Mattel)
4c3a91f1 Super Challenge Baseball (JYTEC)
26a3c844 BASIC Programming
c207f43e BASIC Programming (PAL)
711a2340 Basketball
b31d49f0 Basketball (PAL)
9155dd1d Battlezone
5cc921f6 Battlezone (PAL)
c1e6d7cf Battlezone (prototype 19830502)
63f31af6 Battlezone (prototype 19830512)
1618565b Beamrider
6ed2e636 Beamrider (PAL)
b722bc8f Beany Bopper (20th Century Fox)
624c9345 Beany Bopper (CCE)
c90d4f84 Beat'Em and Eat'Em (Mystique)
e4f66058 Beat'Em and Eat'Em (Dynacom)
461c9f2c Beat'Em and Eat'Em (PAL) (Mystique)
29d28baf Berenstain Bears
5e5ff905 Bermuda (Rainbow Vision)
b8553453 Bermuda (Starsoft)
0fcb5b94 Bermuda Triangle
a8c0aec9 Bermuda Triangle (PAL)
2e8b4b5f Berzerk
d7f66624 Berzerk (PAL)
f973d708 Berzerk (CCE)
9c3a516b Bi! Bi!
1cc3c6a8 Bi! Bi! (2600 Screen Search console)
96dc9a9c Big Bird's Egg Catch
91b8f1b2 The Activision Decathlon (alt)
2452adab The Activision Decathlon - Zehnkampf (PAL)
42395399 Air Raiders (PAL) (unknown)
9a98888c Aquatak (PAL)
70aebb22 Asteroid Belt (PAL)
58010be3 Asteroid Fire (PAL)
70a59647 Asteroids (older?)
e83f5848 Astrowar (PAL)
1712423a Atom Smasher (prototype)
5e67c6a9 Barnstorming (PAL) (unknown)
8bb1dc81 Bermuda (PAL)
e3b6f475 Berzerk (PAL) (unknown)
edb95efa Berzerk (PAL) (unknown, alt)
b0555578 Big Bird's Egg Catch (PAL)
3a4038ac Big Bird's Egg Catch (prototype 19830517)
eeb65efa Big Bird's Egg Catch (prototype 19830502)
9de03520 Big Bird's Egg Catch (prototype 19821208)
9171d624 Billard (PAL)
8dc55df7 Bingo (PAL)
347b9516 Bionic Breakthrough (prototype 19840622)
928e4b47 Bionic Breakthrough (prototype 1984xxxx)
cbeb7a56 Black Hole (PAL)
4b0ee010 Blackjack - Black Jack
7125a8b9 Blackjack (PAL)
c36dde62 Blackjack (PAL) (unknown)
7afb2277 Bloody Human Freeway (prototype)
da7b9dfa Blueprint
71139a5e Blueprint (PAL)
5a95a4f4 Blueprint (prototype)
b4017ee3 BMX Air Master (Atari)
db722dd7 BMX Air Master (PAL) (Atari)
02838b54 BMX Air Master (PAL) (TNT Games)
99a2a654 Bobby Is Going Home - Bobby geht Heim
377f06e2 Bobby Is Going Home (2600 Screen Search console)
7d620b52 Bob Is Going Home (JVP)
23988055 Bobby Is Going Home (Rentacom)
358940e3 Bobby Is Going Home - Bobby Vai Para Casa (CCE)
3e662128 Bobby Is Going Home - Bobby geht Heim Demo (PAL)
f061e27f Bobby Is Going Home - Bobby geht Heim (PAL)
5ebc42c9 Bobby geht nach Hause (PAL) (Quelle)
5c4a04c8 Bobby Is Going Home - Bobby Vai Para Casa (PAL) (CCE)
a44eb837 Bogey Blaster
26b6bfef Boggle (prototype 19780807)
d2f06299 Boing! (PAL)
ad380487 Boing!
bb713c1c Boom Bang (CCE)
c6ec156c Boom Bang (unknown)
5979b0f8 Boom Bang (PAL) (HES)
27b848d6 Boom Bang (PAL) (unknown)
3beda93b Boom Bang (PAL) (Suntek)
09a70e23 Bouncin' Baby Bunnies (prototype)
fea0d6d5 Bowling
c7bc1bca Bowling (PAL)
18f65da8 Bowling (Milmar)
7931c845 Boxen (PAL)
9ece0021 Boxing - La Boxe
0411ae6b Boxing (CCE)
6afbbc0c Boxing (Milmar)
515036f1 Boxing - Box-Champion (PAL)
7fdb4553 Boxing (PAL)
150709c2 Brain Games
ea630e68 Brain Games (PAL)
3037638c Breakout - Breakaway IV
33717471 Breakout (PAL)
9c71d175 Bridge
8db95d1e Bridge (fixed?)
2030f686 Buck Rogers - Planet of Zoom
f8b140fa Buck Rogers - Planet of Zoom (PAL)
1202427c Bugs
d1ddb571 Bugs (PAL)
bd164019 Bugs Bunny (prototype 19830804)
272b8856 Bugs Bunny (prototype 1983xxxx)
df2bc303 Bump 'n' Jump
194f3576 Bump 'n' Jump (PAL)
b1a6a23e Bumper Bash
5d1798c2 Bumper Bash (PAL)
c183fbbc BurgerTime
92f91d36 Burning Desire
f2593d9b Burning Desire (PAL)
db1122e6 Busy Police
2545ff14 Cabbage Patch Kids - Adventures in the Park (prototype 19840524)
e6c20f74 Cabbage Patch Kids - Adventures in the Park (prototype 19840614)
0958f84e Cabbage Patch Kids - Adventures in the Park (prototype 198406xx)
ea375b62 Cabbage Patch Kids - Adventures in the Park (prototype 19840629 & 19840703)
3d5f4684 Cabbage Patch Kids - Adventures in the Park (prototype 19840727)
bc0462a8 Cabbage Patch Kids - Adventures in the Park (prototype 19840821)
19658587 Cabbage Patch Kids - Adventures in the Park (prototype 19840904)
1aab5dc9 Cabbage Patch Kids - Adventures in the Park (prototype 19840907)
dd46ed32 Cabbage Patch Kids - Adventures in the Park (prototype 19840913, alt)
7025d30d Cabbage Patch Kids - Adventures in the Park (prototype 19840913)
73494211 Cakewalk
26c5b6bd Cakewalk - Alarm in der Backstube (PAL)
e9a3fdc3 California Games
c53d0352 California Games (PAL)
e914b8ca Canyon Bomber
a14a81d1 Care Bears (prototype)
7ac3c700 Carnival
fb7e75a1 Carnival (PAL)
420b8248 Casino - Poker Plus
675c7f84 Casino (PAL)
c847e5ec Cat Trax (prototype)
78726cc2 Cat Trax (prototype, alt)
775d3dd9 Catch Time (PAL)
d657269f Catch Time (2600 Screen Search console)
3c4e3f41 Cathouse Blues
77396102 Centipede
44d16280 Centipede (PAL)
ede91baa Centipede (prototype)
aae78b7f Centipede (PAL) (prototype)
086a0cb2 Challenge (unknown)
1f19aa5d Challenge (Zellers)
38902fbc Challenge / Surfer's Paradise (PAL)
74cc37d4 The Challenge of.... Nexar
44ef0404 The Challenge of.... Nexar (PAL)
ef3c90e2 The Challenge of.... Nexar (PAL) (unknown)
57b3d123 The Challenge of.... Nexar (2600 Screen Search console)
3f59bb60 Championship Soccer - Soccer
be28f033 Championship Soccer (PAL)
63e4fc7f Chase the Chuckwagon
e74f1b59 Checkers
ca3d8c74 Checkers (2600 Screen Search console)
6bf197c0 Cheese (prototype 19820521)
a714e79c China Syndrome
7690b0c3 China Syndrome (PAL)
1dfa64df Chopper Command
ad1cad42 Chopper Command (CCE)
e0437d1f Chopper Command (CCE, alt)
e065820a Chopper Command (Digitel)
6be865a5 Chopper Command - Captain Helicopter (PAL)
cdeaf039 Chopper Command (PAL) (SuperVision)
102f3178 Chopper Command (2600 Screen Search console)
96210c6c Chuck Norris Superkicks
a4b9a830 Circus
d2a330a3 Circus Atari - Circus
a280a451 Circus Atari (unknown)
95c9fe2b Circus Atari (PAL)
9dc94535 Circus Atari (PAL) (unknown)
a85ce2db Climber 5 (NTSC)
a0554707 Climber 5 (PAL)
b3e44e5c Coco Nuts
947edb18 Codebreaker - Code Breaker
b1cb7cdc Codebreaker (PAL)
19b52142 Color Bar Generator
4d8a1f6b Colors (PAL) (prototype)
a56d1a00 Comando Suicida
9c326a97 Combat - Tank-Plus
7bee5800 Combat (PAL)
8cabe1fd Combat Two (prototype)
8d3025dc Commando
2c698b31 Commando (alt logo)
b898762d Commando (PAL)
e46583e6 Commando Raid
ec85ec9d Commando Raid (PAL)
0c44d49a Computer Chess (prototype 19780707)
b6c582eb Condor Attack
5c13b1ef Condor Attack (PAL)
e506bdb2 Condor Attack (PAL) (Goliath)
e72b11c7 Condor Attack (PAL) (unknown)
c2dbcefe Confrontation (prototype)
3f6e7e0c Congo Bongo
ff7ed640 Congo Bongo (alt)
015c0e40 Congo Bongo (PAL)
97ba488f Cookie Monster Munch
8ee4c319 Cookie Monster Munch (PAL)
cb377c19 Cookie Monster Munch (PAL) (alt)
ff570220 Corrida da Matematica
cb374f0e Cosmic Ark (Imagic)
f1421b2f Cosmic Ark (Imagic, Selectable Starfield)
fe96d6cf Cosmic Ark (CCE)
f7d29a55 Cosmic Ark (CCE, alt)
c44c0965 Cosmic Ark (PAL) (Imagic)
3194a918 Cosmic Ark (PAL) (Imagic, Selectable Starfield)
08fe413e Cosmic Ark (PAL) (unknown)
1c5a1010 Cosmic Avenger (PAL)
4939ba40 Cosmic Commuter
f9d1144a Cosmic Commuter (CCE)
2511afc4 Cosmic Corridor
47aaa2dd Cosmic Creeps
acfb4dba Cosmic Creeps (PAL)
605c2233 Cosmic Creeps (PAL) (unknown)
27f1ae48 Cosmic Swarm
e3406f38 Cosmic Swarm - Angriff der Termiten (PAL)
89845b00 Cosmic Swarm (2600 screen search console)
2b7d3498 Cosmic Town (PAL)
3806244e Cosmic War (PAL)
1b5e52a7 Crack'ed (prototype 19881128)
ecd891b3 Crackpots
1ed2c5f4 Crackpots (CCE)
3375fca1 Crackpots (CCE, alt)
05ebe4d7 Crackpots (Digivision)
8894f927 Crackpots (PAL) (unknown)
c53e243b Crackpots (2600 Screen Search console)
59fe4666 Crash Dive
b7d80520 Crash Dive (PAL)
a3a3c009 Crazy Climber
b93a7346 Criminal Persuit (PAL)
41b0d615 Cross Force
5c042596 Cross Force - Kreuzfeuer (PAL)
6a076f60 Cross Force (PAL) (unknown)
1f233140 Crossbow
d40e0ffc Crossbow (PAL)
5161a246 Cruise Missile
c5b29962 Crypts of Chaos
9007b5ac Crystal Castles
16f88336 Crystal Castles (prototype 19840104)
d5622d0b Crystal Castles (PAL)
d5d43a7a Cubicolor (prototype)
b053bee5 Cubo Magico
0eb1080c Curtiss (PAL)
21283941 Custer's Revenge
931c45c2 Custer's Revenge (PAL)
7f55c2e9 Dancing Plate - Dancing Plates - Tanzende Teller (PAL)
250c4e3f Dancing Plate (PAL) (Puzzy)
7565c5c4 Dancing Plate (PAL) (unknown)
0481078c Dark Cavern
83900281 Dark Chambers
844ba468 Dark Chambers (PAL)
19e38e50 Dark Chambers (PAL) (prototype)
c127248e Deadly Discs (PAL)
f33a9a2d Deadly Duck
fdf79a60 Death Trap
71afa4d4 Decathlon
0df43d8e Defender
3e8156f8 Defender (prototype 198111xx)
81d5c7e6 Defender (prototype 19811030)
432e8658 Defender (CCE)
08fb3589 Defender (Digivision)
b1722fb0 Defender (PAL)
6481d641 Defender (PAL) (unknown)
93217704 Defender II
8d348d62 Defender II (PAL)
e9305ae2 Demolition Herby
1d6088d8 Demolition Herby (PAL)
677ef10a Demolition Herby (PAL) (unknown)
818927c1 Demon Attack
31c9df5e Demon Attack (fixed?)
42b2dfa9 Demon Attack (PAL)
b962f803 Demon Attack (CCE)
8bd0f9fd Demon Attack (Robby)
b6d6fa1d Demon Attack (Supergame)
b7ad372c Demon Attack (PAL) (unknown)
9b97c3da Demons to Diamonds
934aa0a2 Demons to Diamonds (CCE)
9a61405c Demons to Diamonds (PAL)
442d6289 Depth Charge (prototype)
8bf170ee Der Geheimkurier (PAL)
ab9db991 Der kleine Baer (PAL)
5cd666c2 Der moderne Ritter - Mr. T (PAL)
56ad3b5b Der Vielfrass (PAL)
caa0054e Desert Falcon
711d6648 Desert Falcon (PAL)
85a0be98 Desert Falcon (PAL) (prototype 19870527)
38d9932d Diagnostic Test Cartridge 2.6
24fdc482 Diagnostic Test Cartridge 2.6P (PAL)
e11e5726 Diagnostic Test Cartridge 2.0 (prototype)
8d05d61b Dice Puzzle
f691b853 Dice Puzzle (PAL)
""") + titles("""
d3e48afe Die Ente und der Wolf (PAL)
c8e341b7 Die hungrigen Froesche (PAL)
19bc29bb Die Ratte und die Karotten (PAL)
d3c0b098 Die Unterwasser Bestien - Mariana (PAL)
ee7b80d1 Dig Dug
de5c5553 Dig Dug (PAL)
8c550791 Dig Dug (PAL, alt)
c8150316 Dishaster
bc3602b5 Dodge 'Em - Dodger Cars
0c74479b Dodge 'Em - Dodger Cars (fixed?)
2fbc59cd Dodge 'Em (PAL, Earlier)
10cfc6c0 Dodge 'Em (PAL, Later)
fa1ad9b8 Dodge 'Em (PAL) (unknown)
9e38a7b9 Dolphin
1eff90f1 Dolphin (CCE)
8db92c76 Donald Duck's Speedboat (prototype 19830412)
6f71547f Donald Duck's Speedboat (PAL) (prototype 19830418)
f331b069 Donkey Kong
4ce700be Donkey Kong (Star Game)
c7721daa Donkey Kong (PAL)
5e6527e9 Donkey Kong (PAL) (Pet Boat)
9ef649e5 Donkey Kong Junior
ae444f76 Donkey Kong Junior (PAL)
a1434a22 Donkey Kong Jr (CCE)
0404ea34 Donkey Kong Jr. (Tron)
8320bb37 Double Dragon
5b3d8284 Double Dragon (PAL)
aa79a0e8 Double Dragon (PAL) (CCE)
208f6c20 Double Dunk
c22cd3bc Double Dunk (PAL)
25c762c7 Dragon Defender (PAL) (Ariola)
0d57e23d Dragon Defender (PAL) (Suntek)
ba5dc02c Dragonfire
9b111eea Dragonfire (PAL)
4fcab711 Dragonfire (PAL) (unknown)
4042d3ab Dragster
d26b820b Dragster - Dragster Rennen (PAL)
c38b5bbb Dream Flight (PAL)
2db406dc Dukes of Hazzard
2e09a905 Dukes of Hazzard (prototype)
ae915725 Dumbo's Flying Circus (prototype 19850505)
66b9100a Dumbo's Flying Circus (PAL)
47a78fad Dumbo's Flying Circus (PAL) (prototype 19830711)
f01f7c55 Dune (prototype 19840710)
cf6efb4e Dungeon (prototype 19851122)
6d0a475f E.T. - The Extra-Terrestrial
56cacf65 E.T. - The Extra-Terrestrial (PAL)
508767ff E.T. - The Extra-Terrestrial (CCE)
82b2f050 Earth Attack
8a6c65f0 The Earth Dies Screaming
1d131c84 The Earth Dies Screaming (PAL)
c78ec927 Eggomania
a0543f23 Eggomania (PAL)
7db749d0 Eishockey-Fieber (PAL)
dc5a9d77 Elevator Action (prototype)
91647218 Elf Adventure (prototype 19830525)
0d6b598a Elf Adventure (prototype 19830502)
90c11588 Elf Adventure (prototype 19830422)
2c5e6932 Eli's Ladder
02ddde9f Elk Attack (prototype)
e78fe552 Encounter at L-5
e01a9dde Encounter at L-5 (PAL)
2ef17b2e Enduro
896554db Enduro (CCE)
6b0123b9 Enduro (Digitel)
fc2010ec Enduro (Dynacom)
7db7aa4d Enduro (Supergame)
b1089352 Enduro (Digivision)
67e5e483 Enduro (Robby)
f98649b8 Enduro (Tron)
e49ed673 Enduro (unknown)
fc2d83ac Enduro - Transamerika-Rennen (PAL)
9973b4b5 Enduro (PAL) (unknown)
3366ccb7 The Entity (prototype)
e48ec9dc Entombed
1f95351a Espial
34b80a97 Espial (PAL)
fd424b96 Exocet
5cc39028 Exocet (PAL)
0966e8ed F-14 Tomcat (PAL)
a60e153f Fantastic Voyage
73474b03 Farmyard Fun
38f28235 Farmyard Fun (PAL)
0c0a7a02 Fast Eddie
243c06bf Fast Eddie (CCE)
62388455 Fast Food
defff649 Fast Food (Zirok)
2e3af4bc Fast Food (PAL)
ef9f6781 Fast Food (PAL) (unknown)
991d2348 Fatal Run (PAL)
60b08497 Fatal Run (prototype)
93da13cc Fathom
cd27a95c Fathom (PAL)
31bc54ae Felix Return (PAL)
4f066bc9 Fix-It Felix Sr.
a0a88a0c Fix-It Felix Sr. (PAL)
b0677067 Fix-It Felix Sr. (PAL60)
bc9b5415 Festival (PAL)
c6b6bce5 Feuerwehr im Einsatz (PAL)
ff23f469 Final Approach
e6bec83c Fire Bird (PAL)
aa4d1492 Fire Birds (PAL)
e361fb42 Fire Fighter
1174cb1f Fire Fighter (PAL)
7a8e4ec7 Fire Fly
533b59de Firebug (PAL)
e8295349 Fisher Price
204c928f Fishing Derby
489bb3d7 Fishing Derby (CCE)
1426e632 Fishing Derby - Schneller als der Hai (PAL)
8aa1c41e Flag Capture - Capture
0b5c9815 Flash Gordon (PAL)
c031467d Flippern (PAL)
3b73ee02 Football
92f89aec Football (PAL)
1aaab749 Forest (PAL)
7e9152bc Fox & Goat (PAL)
ad44dff9 Frankenstein's Monster
0e6ce498 Frankenstein's Monster (PAL)
057e5a92 Frankenstein's Monster (prototype)
b13ec413 Freeway
bc9ef45a Freeway (CCE)
8e92bfd1 Freeway (Milmar)
1faf57c3 Freeway (Zellers)
152ee108 Freeway - Das verrueckte Huhn (PAL)
c4f16d4d Frisco
ec5ff220 Frog Demo (PAL)
5874385a Frog Pond (prototype 19820827)
65a0380d Frog Pond (prototype 1982xxxx)
f5e1af92 Frogger
71527c5d Frogger (PAL)
3ba0d9bf Frogger II - Threeedeep!
09cdd3ea Frogger II - Threeedeep! (PAL)
6476c136 Frogs and Flies - Frogs 'n' Flies
1d5cbb9f Frogs and Flies (PAL)
c352f290 Front Line
b61be7a3 Frostbite
5977cf64 Frostbite (Digitel)
37e13033 Frostbite (Video Mania)
f240ac75 Frostbite (CCE)
6b97c2a6 Frostbite (Digivision)
9d88d250 Frostbite - Expedition ins Eis (PAL)
b6b2361d Frostbite (PAL) (unknown)
ff3f327b Fuchs & Schweinchen Schlau (PAL)
d48ebac0 Fun with Numbers
5456cdca Fun with Numbers (PAL)
b53b33f1 Funky Fish (prototype)
df3657f2 Fussball (PAL)
6bcbcd37 G.I. Joe - Cobra Strike
8f67567c Galactic (PAL) (Goliath)
3da30744 Galactic (PAL) (Suntek)
4e9fe271 Galaxian
7a63690f Galaxian (CCE)
563eeb0f Galaxian (Digivision)
a27cc28e Galaxian (PAL)
c209c7f9 Galaxian (prototype 19830105)
6542cc75 Galaxian (prototype 19830204)
d2b39e30 GameLine Master Module ROM
d1efe8bb Gamma-Attack
529debd9 Gangster (PAL)
03c2452c Gangster Alley
d485e58c Gangster Alley - Gangster Ruine (PAL)
f20cadcf Garfield (prototype 19840621)
89eec77e Gas Hog
40699ca5 Gas Hog (fixed?)
fdaa9d20 Gas Hog - Piraten Schiff
c7ac23c7 Gauntlet
3d6b2648 Gefecht im All (PAL)
72a59be5 General Re-Treat (PAL)
6fc46219 Ghost Manor
71367efe Ghost Manor (PAL)
45443d13 Ghostbusters
439fade2 Ghostbusters (PAL)
a3c342b8 Ghostbusters II (PAL)
34375964 Ghostbusters II (PAL) (alt tune)
4e16a8dc Gigolo
44e77fd6 Glacier Patrol
50bb03a4 Glib - Video Word Game
46a9f200 Golf
36f106e7 Golf (PAL)
b89aaeaf Good Luck, Charlie Brown (prototype)
ac8321d8 Gopher
61beb1a6 Gopher (PAL)
6b13e88f Gopher (PAL) (unknown)
9bd137aa Gorf
dee8e883 Gorf (PAL)
3a7b15ff Gorf (prototype)
4adb3f43 Grand Prix (CCE)
db4cca80 Grand Prix (CCE, alt)
a7afdc5f Grand Prix (Robby)
5ab02ae6 Grand Prix (PAL)
88def8da Grand Prix (PAL) (unknown)
5108d36d Grand Prize
c87fccbe Gravitar
a4cac249 Gravitar (prototype 19830412)
5a46d197 Gravitar (CCE)
99c240c1 Great Escape
48d5991f Gremlins
1ff838aa Gremlins (prototype 19840312)
1b8e7dbc Ground Zero (PAL)
e1372b28 Grover's Music Maker (prototype 19830118)
f9e70731 Grover's Music Maker (prototype 19821229)
121738f5 Guardian
23972366 Guardian (prototype)
c3d655ad Gunfight (NTSC)
869e43ca Gunfight (PAL)
0d78e8a9 Gyruss
ba14b37b Gyruss (PAL)
721e95b7 H.E.R.O.
272d3860 H.E.R.O. (CCE)
9785fe8b H.E.R.O. (Tron)
4a5f82ba H.E.R.O. - Helicopter-Held (PAL)
b1b11806 Halloween
3978a823 Halo 2600
c2bcc789 Hangman - Spelling
bfb57767 Hangman (PAL)
85998ae2 Harbor Escape
5c009ea0 Hard-Head (NTSC, prototype)
e4466537 Harem
aa62d961 Haunted House (NTSC)
95e14db7 Haunted House (PAL)
2667b2ab Haunted House (prototype 09-28-81)
6f3a278e Hey! Stop! (PAL)
2063844b Hili Ball (PAL)
01650b7c Hobo (prototype)
66d5ce67 Hole Hunter
3bb2e71d Holey Moley (prototype 19840229)
45ace998 Home Run - Baseball
ebc26875 Home Run (PAL)
1195a6fd Home Run (4K)
e6862972 Hot Action Pak (PAL)
fac18ec4 Hot Wave (PAL)
f05a41e1 Human Cannonball - Cannon Man
3ed1c0d3 Human Cannonball (PAL)
17de8070 Hunt & Score - Memory Match
403b0d89 Hunt & Score (PAL)
57908550 I Want My Mommy
75ab6ba8 I.Q. Memory Teaser (PAL)
adab8cdf Ice Hockey - Le Hockey Sur Glace
34a4d793 Ice Hockey (CCE)
fc3fd6a5 Ice Hockey - Eishockey (PAL)
d3bf1b30 Ice Hockey (PAL) (Bit Corporation)
5b7ce555 Ikari Warriors
f80684a9 Ikari Warriors (PAL)
552e3b21 Imagic Selector ROM
bfd8c8f9 Immies & Aggies
86244c24 Immies & Aggies - Immies and Aggies (prototype)
f06e8235 Inca Gold
b43da2a3 Indy 500 - Race
7f77afc9 Indy 500 (PAL)
4f502c88 Infernal Tower (PAL)
612bd4da Infiltrate
ed030be2 Infiltrate - Nid d'espions (PAL)
b9d549a2 International Soccer
5cf82c0a International Soccer (PAL)
5cf0902b International Soccer (PAL) (unknown)
4dc2a674 IQ 180
b311e13f Ixion (prototype)
34d3ffc8 James Bond 007
caff296a Jammed
fc11bf67 Jawbreaker
68d10eb0 Jawbreaker (PAL)
c6f2134c Jawbreaker (PAL) (unknown)
d56cfcac Jawbreaker (PAL) (unknown, alt)
52ff8027 Journey Escape
cf1144ba Journey Escape - Rock 'n' Roll Escape (PAL)
a07b3304 Joust
d27a003f Joust (PAL)
78a4d4f4 Joust (prototype 19830809)
e88abe30 Joust (prototype 19830705)
5c345bac Jr. Pac-Man
a1aa87dd Jr. Pac-Man (PAL)
4cd2b0f0 Jumping Jack (PAL)
0123617b Jungle Fever
9c3e8734 Jungle Hunt
dcf3dd69 Jungle Hunt (CCE)
86ae30bb Jungle Hunt (CCE, alt)
cce0a94a Jungle Hunt (PAL)
35804e38 Jungle Hunt (prototype 19830203)
a26630cf Jungle Hunt (prototype 19830225)
9517ee0e Kabobber (prototype 19830725)
813f00f6 Kaboom!
b4901d54 Kaboom! (CCE)
63f8f529 Kaboom! - Schneller als der Knall (PAL)
85cb187c Kamikaze Saucers (prototype)
b9ab57e6 Kangaroo
b3b2a251 Kangaroo (PAL)
f292722e Kangaroo (prototype 19830119)
e81eafe8 Kanguru
ac0a9ce0 Karate
86c21e13 Karate (PAL)
48e8b59d Karate (PAL) (unknown)
6c87e640 Katastrophen-Einsatz (PAL)
3e55f3a1 Keystone Kapers
a963b50e Kaystone Kapers (Digitel)
6f872ffc Keystone (Tiger Vision)
39a5ba90 Keystone Kapers (Digivision)
33510e05 Keystone Kapers (Robby)
98e8678f Keystone Kapers (Shock Vision)
c9a64ff8 Keystone Kappers (CCE)
ec9199da Keystone Kappers (CCE, alt)
bf13ce6e Keystone Keypers (Zirok)
f519067b Keystone Kapers (unknown)
5d27f7fb Keystone Kapers - Raueber und Gendarm (PAL)
966b0221 Keystone Kapers (PAL) (unknown)
f21bec5e King Arthur (PAL)
cb6f5617 King Kong
e793edaf King Kong (PAL)
ea99089a King Kong (PAL) (alt)
a8aaf68b Klax (PAL)
6bc47721 Klax (prototype 19900818)
ce778afd Klax (prototype 19900614)
acea70a6 Knight on the Town
8998b0ef Knight on the Town (PAL)
d9bd009b Kool-Aid Man
1a67e6ed Krull
632e5244 Krull (CCE)
8dcff2e8 Krull (prototype 19830527)
d77552e9 Kung Fu (PAL)
b3091531 Kung Fu Superkicks - Pursuit of the Ninja (PAL)
5fea6e51 Kung-Fu Master
b9215ec6 Kung Fu Master (CCE)
7bb76266 Kung-Fu Master (PAL)
45628bd3 Kwibble (prototype)
79bd22e2 Kyphus (prototype)
4f2bc502 Labyrinth (PAL)
f197bbcc Lady in Wading
3717886e Landung in der Normandie (PAL)
5ee1f4dd Landungskommando (PAL)
bb71be44 Laser Base (PAL)
99365f26 Laser Blast
f1e17e7e Laser Blast (CCE)
4f2d6eae Laser Blast (prototype 19800808)
de02eab3 Laser Blast - Duell im Weltall (PAL)
81c413a4 Laser Gate
834bd825 Laser Gate (PAL)
4b7865af Laser Gates
1785047a Laser Gates (PAL)
d5840593 Laser Volley (Zellers)
ef4ff656 Lasercade (prototype)
7e30ddc0 The Last Starfighter (prototype)
b2a2ff31 Lochjaw
7994bf16 Lock 'n' Chase
eea98b1a Lock 'n' Chase (PAL)
c1c0dc32 Lock 'n' Chase (PAL) (unknown)
d23cd66c London Blitz
f9b23f09 Looping (prototype)
59b96db3 The Lord of the Rings - Journey to Rivendell (prototype)
e735bb54 The Lord of the Rings - Journey to Rivendell (prototype, alt)
551bdd37 Lost Luggage
7ed4c019 Lost Luggage (alt)
6069bdd5 Lost Luggage - La valise piegee (PAL)
13e1c83d M*A*S*H
bf20d0b7 MASH (CCE)
3cfe9e4a MASH (CCE, alt)
ae6bf13f M*A*S*H (PAL)
ffd8dbe4 Mafia (PAL)
14f126c0 MagiCard
65790ef9 Malagai
b807b775 Mangia'
4a2982a5 Mangia' (PAL)
f8a8b470 Marauder
5c008825 Marauder (PAL)
e521497f Marble Craze (NTSC)
ae1cfdbc Marble Craze (PAL)
4d281ee3 Marine Wars
005183fa Marine Wars (PAL)
229512e4 Marineflieger - River Raid II (PAL)
8fbf7e90 Mario Bros.
a88ccfa1 Mario's Bros.
99c20f2d Mario Bros. (Zirok)
26442d60 Mario Bros. (PAL)
dd196d6c Master Builder
c0b86ec7 Master Builder - Super Baumeister (PAL)
0603e177 Masters of the Universe - The Power of He-Man
ccc90c98 Math Gran Prix
4eefe843 Math Gran Prix (PAL)
0098e428 Maze Craze - A Game of Cops 'n Robbers - Maze Mania - A Game of Cops 'n Robbers
1ddccc7d Maze Craze (unknown)
328075b8 Maze Craze - A Game of Cops 'n Robbers (PAL)
add0115d McDonald's - Golden Arches Adventure (prototype 19830606)
9e6ae8c2 Mega Force
42a22f23 Mega Force (PAL)
f82ee4cb Mega Force (PAL) (alt)
b35af763 Mega Funpak (PAL)
26914ce0 MegaBoy
33edc33e MegaMania - A Space Nightmare
7e879511 Megamania (Dynacom)
56bd0b16 Megamania (CCE)
436e6ec9 Megamania (Digitel)
797e148e MegaMania - A Space Nightmare - Ein Alptraum im Weltall (PAL)
89b8a859 MegaMania (PAL) (unknown)
420ff853 Mein Weg - My Way (PAL)
7955b3be Meltdown (prototype)
98d3aeb9 Medieval Mayhem
9cbc1023 Medieval Mayhem (PAL)
5c5447b9 Midnight Magic
6cf038fa Midnight Magic (PAL)
9aee6020 Mighty Mouse
ccc82dd0 Millipede
""") + titles("""
82d88744 Millipede (prototype 19840104)
41332631 Millipede (prototype 1984xxxx)
eea33418 Millipede (PAL)
dcb13020 Millipede (PAL) (prototype)
7cc6c991 Mind Maze (prototype 19841010)
bd08d915 Miner 2049er - Starring Bounty Bob
67d2837b Miner 2049er - Starring Bounty Bob (prototype)
f9851d21 Miner 2049er - Starring Bounty Bob (PAL)
71e814e9 Miner 2049er Volume II
bfa477cd Miner 2049er Volume II (PAL)
c799e944 Mines of Minos
b8a0c9b3 Mines of Minos - Im Labyrinth der Roboter (PAL)
d591299b Mines of Minos (PAL) (unknown)
28562315 Miniature Golf - Arcade Golf
9c18c7b6 Miniature Golf (PAL)
b649c1dc Miss Pack Man (PAL)
b1497e10 Miss Piggy's Wedding (prototype 19830624)
4b0b2db6 Miss Piggy's Wedding (prototype 1983xxxx)
20936741 Miss Piggy's Wedding (prototype 1983xxxx, alt)
cff14904 Missile Command
db910d47 Missile Command (alt)
dbdfefb7 Missile Command (PAL)
ac80976b Missile Control (PAL) (Video Gems)
b9155596 Missile Command (PAL) (unknown)
c7c0b5c6 Missile Command (prototype)
b959a92f Mission 3,000 A.D. - Mission 3000
55b140fe Mission 3,000 A.D. - Mission 3000 (PAL)
a567da14 Mission 3,000 A.D. - Mission 3000 Demo (PAL)
b70f52dc Mission Survive (PAL)
4a37b4a7 Mission Survive (PAL) (alt)
50afe04b Mogul Maniac
0f45ee38 Mole Hunter (PAL)
264fd499 Monkey Music (prototype 19820818)
ab0f6091 Monster Cise (prototype)
e680a1c9 Montezuma's Revenge - Featuring Panama Joe
d641ef2d Moon Patrol
82600233 Moon Patrol (CCE)
2fbab601 Moon Patrol (Intellivision)
5f774d1d Moon Patrol (Tron)
373c3a82 Moon Patrol (PAL)
28467ee2 Moon Patrol (prototype 19830516)
85361ff8 Moon Patrol (PAL) (prototype 19830516)
4b2ad69d Moon Patrol (prototype 19830704)
f6536071 Moon Patrol (prototype 19830726)
c9d631a0 Moon Patrol (prototype 19830731)
450b5c57 Moonsweeper
bb513282 Moonsweeper (Activision)
b72fc86a Moonsweeper (PAL)
c71bc0d3 Moto Laser
1bd58e61 Motocross
36feb44c Motocross - Motorcross - Motocross (PAL)
b0ae97ec Motocross (PAL) (Suntek)
0d1bc1cb Motocross Racer
89998e29 MotoRodeo
9260f839 MotoRodeo (PAL)
ed778991 Mountain King
5f6c51c5 Mountain Man (PAL)
9ddd45d3 Mouse Trap
18b3c907 Mouse Trap (PAL)
860a47a1 Mr. Do!
9fedc6ae Mr. Do! (PAL)
044735b9 Mr. Do!'s Castle
df16293c Mr. Do!'s Castle (later prototype)
1df5a192 Mr. Do!'s Castle (prototype 19840312)
0d3eba3a Mr. Postman (Digitel)
eabfc547 Mr. Postman - O Carteiro (CCE)
a7b03aa5 Mr. Postman (unknown)
16980cb8 Mr. Postman - Der Postmann (PAL)
b2d08fc9 Ms. Pac-Man
215b16b1 Ms. Pac-Man (CCE)
24cbf34c Ms. Pac-Man (PAL)
f0834d11 Ms. Pac-Man (prototype)
bd133d59 The Music Machine
5f5da13b My Golf (PAL)
0d2cbd53 My Golf (PAL) (fixed?)
e9e0c511 My Golf (PAL) (CCE)
8755c57c A Mysterious Thief (prototype)
ef34a713 A Mysterious Thief (prototype, alt)
def78b09 A Misterious Thief
33a176e8 A Misterious Thief (alt)
a86e1ad8 Name This Game
5ebb5cbb Name This Game (Digitel)
3b7e600c Name This Game (PAL) (unknown)
67fe1f3e Netmaker (PAL)
600d8a96 Night Driver
b028e338 Night Driver (PAL)
5bca5c2d Night Stalker (PAL)
16885278 Nightmare
b733f921 Nightmare (PAL)
8941caea No Escape!
ae03d1b3 No Escape! (PAL)
9b443896 Nuts
d76d5f14 Nuts (PAL)
8cd715c1 Nuts (PAL) (unknown)
29a51ea4 Obelix
a835d5c2 Obelix (PAL)
c6617840 Ocean City
8df953c1 Octopus (PAL)
a09779ea Off the Wall
182af080 Off the Wall (PAL)
066ec995 Off Your Rocker (prototype)
86f99b5e Oink!
d63bbf34 Oink! (CCE)
7eb46148 Oink! - Das Schweinchen und der Wolf (PAL)
95121f77 Oink! (PAL) (unknown)
e9876116 Omega Race
0d12fd9b Open, Sesame! - Sesam, Oeffne Dich (PAL)
23a8d1af Open Sesame (PAL)
34721d7b Oscar's Trash Race
4cc88058 Oscar's Trash Race (PAL)
3b06e5b1 Oscar's Trash Race (prototype 19830330)
06191c30 Oscar's Trash Race (prototype 19821203)
171ae72f Othello
8b932a9e Othello (alt)
ab337a10 Othello (PAL)
5c341787 Othello (PAL) (alt)
ca4d03fb Out of Control
68dd7acd Outlaw - Gunslinger
64f136d2 Outlaw (PAL)
8155dccf Oystron
14f8f820 Pac Kong (PAL) (Goliath)
b3f7cf8a Pac Kong (PAL) (Funvision)
d3d0cc39 Pac Kong (unknown)
db66a04d Pac-Kong (PAL) (Suntek)
ddc9a881 Pac-Man
d8808375 Pac Man (CCE)
a626ef9f Pac Man (CCE, alt)
80cbd5d8 Pac Man (Digitel)
4947ef99 Pac-Man (PAL)
d338860d Panda (PAL) (Suntek)
af417a00 Panda Chase (PAL)
90d50d65 Panda Chase (PAL) (unknown)
40e4bc6a Parachute (PAL)
07594314 Peek-A-Boo (prototype)
33c7f94f Pega Ladrao
7667e739 Pengo
f99f2cfb Pengo (PAL)
46b53f35 Pengo (prototype)
7ac99b5c Pepsi Invaders - Coke Wins
d0c6fc32 Pete Rose Baseball
5b47448c Peter Penguin (PAL)
8a51b854 Phantom Tank - Phantom-Panzer (PAL)
9213493b Phantom Tank (PAL) (Puzzy)
5ce11537 Phantom Tank (PAL) (unknown)
d3cc4d5c Phantom Tank - Tanque Fantasma (PAL)
a99dce32 Phanton Tank (Digivision)
69d3abc5 Phantom UFO (PAL)
b12b175a Phantompanzer II (PAL)
c6b82fc6 Pharaoh's Curse (PAL)
4f9277c9 Pharaoh's Curse (PAL) (unknown)
c17c5f64 Pharaoh's Curse (unknown)
6ac647a1 Philly Flasher
6ae1b66c Phoenix
f43e6ab4 Phoenix (CCE)
d76a8618 Phoenix (unknown)
99d5b4bf Phoenix (Zirok)
743cfaac Phoenix (PAL)
cb76a9d4 Pick 'n' Pile (PAL)
0cdd8475 Pick Up (prototype)
1d507a61 Picnic
c8bc1076 Picnic (PAL)
40355166 Piece o' Cake
27673d7c Pigs in Space - Starring Miss Piggy
2adb9a1f Pigs in Space - Starring Miss Piggy (PAL)
86a5b934 Pigs in Space - Starring Miss Piggy (prototype)
65e077f1 Pimball
097ce7ad Pitfall II - Lost Caverns
39918cae Pitfall II - Lost Caverns (alt)
f29cf61d Pitfall II - Lost Caverns (PAL)
42ad47bf Pitfall! - Pitfall Harry's Jungle Adventure
03cf3b2f Pitfall (CCE)
ad2224e6 Pitfall (Supergame)
1fc7038f Pitfall (Genus)
4e11f28d Pitfall (Star Game) (aka Tom Boy)
ff7841d2 Pitfall! - Abenteuer im Urwald (PAL)
38630571 Pitfall! - Pitfall Harry's Jungle Adventure (PAL) (unknown)
61e6f17a Pitfall! - Pitfall Harry's Jungle Adventure (prototype)
79c93300 Pitfall! - Pitfall Harry's Jungle Adventure (prototype, older)
b9a9264e Pizza Chef
a240f751 Pizza Chef - Pizza Time (prototype)
eea8b688 Planet of the Apes (prototype)
1e8ebb51 Planet Patrol
367e9416 Planet Patrol (CCE)
06cb648f Planet Patrol (CCE, alt)
86756f84 Planet Patrol - Planeten Patrouilie (PAL)
92cf5728 Planet Patrol - Planeten Patrouilie (PAL) (alt)
9f20eeca Planet Patrol (PAL) (Play Video)
6fb4dff1 Planet Patrol (PAL) (unknown)
d5a5eb9e Plaque Attack
67b613a1 Plaque Attack (Dynacom)
10e1dee7 Plaque Attack (CCE)
e66adf82 Plaque Attack (Digivision)
1575f38d Plaque Attack - Schutzt Eure Zaehne (PAL)
bc9ab994 Plaque Attack (PAL) (unknown)
d6def82d PlayAround Demo
35589cec Pleiades (prototype)
7b9d4c75 Plug Attack
25b78f89 Polaris
db376663 Polaris (PAL)
a3caf6e3 Polaris (prototype 19830217)
acf49e9b Polaris (prototype, alt)
bd822518 Pole Position
a0eb1b3b Pole Position (alt)
7852d5b4 Pole Position (CCE)
44567b43 Pole Position (Tron)
a2a5b071 Pole Position (PAL)
d16f2a66 Pole Position (prototype 19830515)
8c0b57d9 Polo (prototype)
83d8a362 Pompeii (prototype)
fe24be60 Pooyan
fc141c20 Pooyan (PAL)
1b0f5ba3 Pooyan (PAL) (unknown)
7d287f20 Popeye
742ac749 Popeye (PAL)
393e0590 Popeye (prototype)
add0b98a Porky's
ccf597d8 Pressure Cooker
a0a671d9 Pressure Cooker (CCE)
50aad095 Pressure Cooker (PAL)
ea3bff1c Private Eye
a21ceceb Private Eye (CCE)
7bdd9912 Private Eye (PAL)
6f22448d Pygmy (PAL)
cd8a1463 Pyramid War (PAL)
43a24f04 Pyramid War (PAL) (alt)
ce63ff9b Pyramid War (PAL) (alt 2)
54142e3e Q*bert
541fbe98 Q*bert (PAL)
d605bb61 Q*bert (PAL) (Atari)
d9f499c5 Q*bert's Qubes
0da0d447 Qb (NTSC)
06d7cebe Qb (PAL)
8d3c887b Quadrun
13f7be48 Quadrun (prototype 19821206)
35592d43 Quadrun (prototype 1983xxxx)
f9f58dd3 Quest for Quintana Roo
929c8065 Quest for Quintana Roo (PAL)
057440fe Quick Step!
a8ebe2dc Quick Step! (PAL)
f1c824e5 R2D Tank (prototype)
dd1e5638 Rabbit Transit (prototype 19830829)
18954066 Racing Car (PAL)
f78489b0 Racing Car (unknown)
7eef9ac0 Racquetball
c685edd4 Racquetball (alt)
35247351 Racquetball (unknown)
b93f52ba Racquetball (PAL)
5c071f26 Racquetball (PAL) (unknown)
47c8c308 Rad Action Pak (PAL)
7efdcaf1 Radar
c29f7285 Radar Lock
d7c72da0 Radar Lock (PAL)
3d1292f8 Raft Rider
e05fe273 Raiders of the Lost Ark
61110158 Raiders of the Lost Ark (PAL)
39af5048 Raiders of the Lost Ark (prototype 19820614)
3d0720d0 Raketen-Angriff (PAL)
582d5b62 Ram It
dacd41f7 Ram It (PAL)
4a4dee43 Ram It (PAL) (unknown)
f0b446ac Rampage!
5b2c2f22 Rampage! (PAL)
1619e222 Reactor
d4f33bc9 Reactor (PAL)
3c5a1b5f RealSports Baseball
1257afde RealSports Baseball (prototype 19820709)
2e585d2f RealSports Baseball (prototype 1982xxxx)
364feaa6 RealSports Basketball (PAL)
3398a1b2 RealSports Boxing
36f5b4bb RealSports Boxing (PAL)
f89f64ef RealSports Football
d5e2141d RealSports Football (prototype)
02d89819 RealSports Soccer - Football - RealSports Soccer
0cbaa09c RealSports Soccer - Football - RealSports Soccer (alt)
eb790199 RealSports Soccer - Football - RealSports Soccer (PAL)
94ecfbe7 RealSports Soccer - Football - RealSports Soccer (prototype)
379001a0 RealSports Tennis
e4731615 RealSports Tennis (PAL)
6e65c077 RealSports Tennis (prototype)
54fc9eb2 RealSports Volleyball
bcc23410 RealSports Volleyball (PAL)
b404ac55 Read RIOT
20b41fc2 Red Vs. Blue - Football (prototype)
a509ad53 Rescue Terra I
0c139bb8 Resgate Espacial
243a36df Revenge of the Beefsteak Tomatoes
183a87e3 Riddle of the Sphinx
e9e19a63 Riddle of the Sphinx (PAL)
c820bd75 River Patrol
c3eb7e1e River Raid
1c52f71c River Raid (CCE)
b5a828c1 River Raid (CCE, alt)
09e99415 River Raid (Digitel)
32c189d5 River Raid (Galaga Games)
64955e0d River Raid (Supergame)
7596cd51 River Raid (Digivision)
e5ef464c River Raid (Genus)
9aee6e8e River Raid (Polyvox)
9a8c8ab7 River Raid (Robby)
818df711 River Raid (Star Game)
6efb4ac1 River Raid - Jagdflieger (PAL)
760d3095 River Raid (PAL) (Galaga Games)
8fba2025 River Raid (PAL) (unknown)
27d2df2c River Raid II
55682880 River Raid II (Digitel)
56763fff River Raid II (Digimax)
8c2ecc8c River Raid II (Supergame)
d9759ebc River Raid II (PAL)
a8ff0490 River Raid III (Digitel)
227dcda9 River Raid III (Supergame)
cb79c061 Road Runner
ea58c541 Road Runner (CCE)
7a423931 Road Runner (PAL)
2fd86554 Road Runner (prototype 19840625)
df96102b Robin Hood
c04d402b Robin Hood (PAL)
e442d8ae Robin Hood (PAL) (Quelle)
e127c012 Robot Tank
cded5569 Robot Tank - Rebellion der Roboter (PAL)
9d51c969 Roc 'n Rope
505890ab Roc 'n Rope (PAL)
91434dc6 Rocky & Bullwinkle (prototype 19830420)
f2104e7b Rodeo Champ (PAL)
f27fc3be Room of Doom
63a5edd5 Room of Doom - Raum ohne Ausweg (PAL)
37f23cb8 Rubik's Cube
47bfd42c Rubik's Cube 3-D (prototype)
96a5dcba Rush Hour (prototype)
8b2396d9 Rush Hour (prototype, alt)
1ace870b Rush Hour (prototype, alt 2)
e681f62e Rush Hour (prototype, alt 3)
0e3f02fd Rush Hour (prototype, alt 4)
9b43f7ec Rush Hour (prototype, alt 5)
7403592b Saboteur (prototype 19830520)
6ca12211 Saboteur (prototype 19830609)
2e43af7b Saboteur (prototype 19830615)
c359c13d Saboteur (prototype 19830902)
7efe0286 Saboteur (prototype 19831220)
ef858ab2 Save Mary! (prototype 19890403)
eb2e801d Save Mary! (PAL) (prototype 19911024)
01e18f53 Save Mary! (prototype 19891121)
c422160a Save Our Ship (PAL)
c15a66e7 Save Our Ship (unknown)
9a346ce2 Save the Whales (prototype)
498e98bb Schiessbude (PAL)
3869182c Scuba Diver
83b4eb19 Sea Battle
5d3c699e Seahawk (PAL)
5cc76c35 Sea Hawk
5224dc7b Sea Hawk (unknown)
5c7035a5 Sea Hawk (CCE)
c4d18781 Sea Hunt (CCE)
f94a8aec Sea Hunt (unknown)
e913a209 Seamonster - Monstre des Mers
d6490bf3 Sea Monster - O Monstro Marinho (CCE)
7a8c2d7c Sea Monster - See-Monster (PAL)
3a1a392b Sea Monster (PAL) (Puzzy)
8df3a809 Sea Monster (PAL) (unknown)
8658e8d9 Seaquest
b78844f1 Seaquest (CCE)
18d0ffd0 Seaquest (CCE, alt)
90a325e8 Seaquest (Dynacom)
f246f1b4 Seaquest (Digivision)
c439f336 Seaquest (Dinatronic)
01fb2a60 Seaquest - Rettung aus der Tiefe (PAL)
b157a5c3 Seawolf (NTSC)
c9452b1b Seawolf (PAL)
e4ddefca Seawolf 3 (PAL) (prototype 19810323)
d16c45f9 Secret Agent (prototype)
93c9eb47 Secret Quest
f4337a77 Secret Quest (PAL)
6c6c3249 See Saw (PAL)
d457b245 Sentinel
f86448f5 Shark Attack
510c750d Shark Attack (PAL)
b89aff8b Shootin' Gallery
05e98494 Shootin' Gallery (PAL, prototype)
6f6fb3d6 Shooting Arcade (prototype 19890919)
1aee6f09 Shooting Arcade (PAL) (prototype 19900116)
253d6396 Shuttle Orbiter
8e81a2a4 Sinistar (prototype 19840213)
da33fda7 Sinistar (prototype 19840123)
81e73728 Sinistar (prototype 19840104)
9721c332 Sinistar (prototype 1984xxxx)
eb792891 Sir Lancelot
bb4d1430 Sir Lancelot (PAL)
6ee721f7 Skate Boardin'
28180111 Skate Boardin' (PAL)
57d69b13 Skeet Shoot
ebc576a0 Skeet Shoot (PAL)
5df00a09 Ski Hunt (PAL)
e20a00b3 Ski Run (PAL)
35f80a22 Skiing - Le Ski
6aa48f37 Skiing (Milmar)
6c2033f6 Skiing - Ski Weltcup (PAL)
a23eaac5 Sky Alien (PAL)
00312ea9 Sky Diver - Dare Diver
6a84ec3f Sky Diver (PAL)
a1ecdf0e Sky Patrol (prototype)
cc6e0f22 Sky Skipper
""") + titles("""
21e1a9c7 Sky Skipper (PAL)
cb378d95 Slot Machine - Slots
6463efcf Slot Machine (PAL)
177dbdf8 Slot Racers - Maze
cbc87a48 Slot Racers (PAL)
8d3417f5 Smash Hit Pak (PAL)
e0624a7f Smurf - Rescue in Gargamel's Castle
d8666b94 Smurf - Schtroumpfs - Pitufo (PAL)
ad89c697 Smurfs Save the Day
5c5b9e1a Snail Against Squirrel - Schnecke gegen Eichhoernchen (PAL)
3b6c9c63 Snail Against Squirrel (PAL) (unknown)
93b17c39 Sneak 'n Peek
52a5cd2a Sneak 'n Peek (PAL) (unknown)
d1039967 Snoopy and the Red Baron
5cd16af5 Snoopy and the Red Baron (Intellivision)
576c6c44 Snoopy and the Red Baron (CCE)
0ecf6fc4 Snoopy
82947a46 Snoopy and the Red Baron (PAL)
35310cbd Snoopy (PAL) (Century)
ca0fedaa Snoopy and the Red Baron (prototype 19830527)
4736c654 Snow White and the Seven Dwarfs (prototype 19830209)
38598a9a Snow White and the Seven Dwarfs (prototype 19821109)
ebc723c0 Soccer
d2ca6ce8 Solar Fox
990046f2 Solar Fox (PAL)
b996988a Solar Fox (prototype)
a970b3e3 Solar Storm
dd8efc87 Solar Storm (PAL)
2b87850e Solaris
b1e6acb6 Solaris (PAL)
66f93d8c Solaris (prototype)
c7734be6 Sorcerer
e5dbfed1 Sorcerer's Apprentice
22682f1e Sorcerer's Apprentice (alt)
b8892afc Sorcerer's Apprentice (PAL)
efc5943f Sorcerer's Apprentice (prototype)
0d61ce7d Space Adventure
b34a3e57 Space Attack
98ff8d2f Space Attack (PAL)
ce7268b3 Space Canyon
3b0ffd89 Space Cavern
72876779 Space Cavern - Les guerriers de l'espace (PAL)
e10b1cf9 Space Instigators
a6e867b3 Space Invaders
71627b6d Space Invaders (alt)
4840d2b7 Space Invaders (fixed?)
d1ef5725 Space Invaders (CCE)
a8f04cb1 Space Invaders (PAL)
ab24d73e Space Jockey
d74f40ff Space Jockey (PAL)
d796dacb Space Jockey (PAL) (unknown)
404f0a9f Space Raid (PAL)
0df11d0d Space Raid (PAL) (alt)
30ec1efc Space Raid (PAL) (King Tripod Enterprise Co.)
8fffc351 Space Robot
1778a4ae Space Robot (unknown)
15496008 Space Robot (PAL)
3749a0fe Space Robot (PAL) (unknown)
dd210cf3 Space Shuttle - A Journey Into Space
123f2a0b Space Shuttle - A Journey Into Space (alt, FE bankswitching)
600e7c77 Space Shuttle - A Journey Into Space - Eine Reise ins All (PAL)
f09f489f Space Tunnel - Weltraum-Tunnel
1b62e1b8 Space Tunnel - Le Tunnel de l'Espace (Puzzy)
295d0ded Space Tunnel - O Tunel Espacial (CCE)
0596c056 Space Tunnel - Weltraum-Tunnel (PAL)
28bc5a4d Space Tunnel (PAL) (Puzzy)
65622f2a Space War - Space Combat
0c84be58 Space War (PAL)
2954d22d Spacechase
cfacb2ef Spacechase (PAL)
e554d7d0 SpaceMaster X-7
6d842f66 Spectracube Invasion (PAL)
12445c9e Spiders (prototype)
bf0941f6 Spider Fighter
17765bb7 Spider Fighter (CCE)
9a9f7a1f Spider Fighter (Dynacom)
b2fbce50 Spider Fighter (Intellivision)
6811f606 Spider Fighter (Digivision)
8cde157e Spider Fighter - Monster greifen an (PAL)
13da48fa Spider Fighter (PAL) (unknown)
a7fcc520 Spider Kong (PAL) (unknown)
fbc1911d Spider Maze
59b9fff1 Spider Maze (PAL)
ac53d608 Spider Monster - Inca Gold (PAL)
4dfea848 Spider-Man
8feaaa0d Spider-Man (PAL)
f873f7f9 Spiderman (PAL) (Quelle)
4347ae8e Spiderdroid
50efea8d Spike's Peak
13537536 Spike's Peak (PAL)
f058455d Spinning Fireball (PAL) (unknown)
fa40c6d3 Spinning Fireball - Fire Spinner - Fireball Spinner (prototype)
f497456e Spinning Fireball - Fire Spinner - Fireball Spinner (prototype, alt)
093507d8 Spitfire Attack
cf886fa5 Sports Action Pak (PAL)
dd183a4f Springer
3025541e Springer (PAL)
c495904e Sprint Master
040f0b14 Sprint Master (PAL)
4f804e49 Spy Hunter
09756e40 Spy Vs. Spy (PAL)
d37f3fb3 Squeeze Box
ac2920ef Squirrel - O Esquilo
b4212adb Squoosh (prototype)
fe44446e Squoosh (prototype, alt)
1b5b0212 Sssnake
9365d8d3 Sssnake (PAL)
740800f3 Stampede
16ef428e Stampede (Intellivision)
4585c22a Stampede - Lasso-Helden (PAL)
0732e6de Stampede (PAL) (unknown)
07d45188 Star Fire (NTSC)
d7dfdfdf Star Fire (PAL)
915ec040 Star Fox
2ae193ee Star Raiders
ff59b8e2 Star Raiders (PAL)
497a41b8 Star Raiders (prototype)
6609267e Star Ship - Outer Space
936a596d Star Strike
9c76e9ce Star Strike (PAL)
820ea8a2 Star Trek - Strategic Operations Simulator
031e509f Star Trek - Strategic Operations Simulator (PAL)
4fe8477f Star Voyager
ed585369 Star Voyager (CCE)
c76530e1 Star Voyager (CCE, alt)
aff3b46e Star Voyager (PAL)
9e36d347 Star Wars - Jedi Arena
3bd1cda3 Star Wars - Jedi Arena (PAL)
0886a55d Star Wars - Return of the Jedi - Death Star Battle
2a2bd248 Star Wars - Return of the Jedi - Death Star Battle (PAL)
d113f5fe Star Wars - Return of the Jedi - Ewok Adventure (PAL)
939550e7 Star Wars - Return of the Jedi - Ewok Adventure (prototype)
65c31ca4 Star Wars - The Arcade Game
273bda48 Star Wars - The Arcade Game (PAL)
fa4a0e53 Star Wars - The Arcade Game (prototype 19840103)
47efd61d Star Wars - The Arcade Game (prototype 19840405)
665077d0 Star Wars - The Arcade Game (prototype 19831205)
04b83443 Star Wars - The Arcade Game (prototype 19831215)
39bc1d6c Star Wars - The Arcade Game (prototype 19831223)
ee8c9a89 Star Wars - The Empire Strikes Back
b1ddc9a6 Star Wars - The Empire Strikes Back (PAL)
cde3530e Stargate
d3f6a968 Stargate (PAL)
fca9c17b Stargunner
25248b4b StarMaster
058c7dac StarMaster - Kommando Galaxis (PAL)
04b684fe StarMaster - Kommando Galaxis (PAL) (fixed?)
8f3449ce StarMaster (PAL) (unknown)
5f6c32c3 Steeplechase
6aad3f22 Steeplechase (PAL)
9ba7be18 Steeplechase (prototype 19800415)
a76e93bf Stellar Track
8bcdb222 Stone Age
04725fa5 Stopp die Gangster (PAL)
02cfe4a3 Strahlen der Teufelsvoegel (PAL)
2af91a81 Strategy X
14ce4c53 Strategy X (PAL)
fb29e31f Strawberry Shortcake - Musical Match-Ups
193579b0 Strawberry Shortcake - Musical Match-Ups (PAL)
47592880 Street Racer - Speedway II
c39ab46a Street Racer (PAL)
bb91ffa6 Stronghold
6354ff4c Stunt Cycle (prototype 19800721)
ea30cdd5 Stunt Man
5069d7da Sub-Scan
c3105d0b Sub-Scan (PAL) (unknown)
3262960a Submarine Commander
2ab951f7 Subterranea
6c74afed Subterranea (PAL)
b9cd3f86 Summer Games
0c3c5ba9 Summer Games (PAL)
f305ba47 Super Action Pak (PAL)
2245f170 Super Baseball
c3704b73 Super Baseball (PAL)
bff44c80 Super Baseball (CCE)
0b629d9b Super Box (CCE)
b0f20d31 Super Breakout
171dbe92 Super Breakout (alt)
79ec7688 Super Breakout (PAL)
55f02efe Super Challenge Football - Football
c3a3f073 Starpath Supercharger
de97103d Super Cobra
380d78b3 Super Cobra (PAL)
935ff66a Super Ferrari (PAL)
d6888bc7 Super-Ferrari (PAL) (Quelle)
4d07b643 Super-Ferrari (unknown)
c9b16f3c Super Football
676a7a8f Super Futebol (CCE, Football)
d3004956 Super Football (PAL)
dd18b531 Super Futebol (CCE, Soccer)
c82fec7c Super Hit Pak (PAL)
2c94f6e8 Super Kung-Fu (PAL)
c1f30e80 Super Soccer
107de061 Super Tenis (VGS)
7070af33 Super Tennis (CCE)
8203b40e Super Tennis (Tron)
5423dc84 Super Voleyball
a4f590f7 Super-Cowboy beim Rodeo (PAL)
39562bd7 Superman
afd7317b Superman (fixed?)
1454c45a Superman (CCE)
2c509a65 Superman (PAL)
50972ecd Superman (PAL) (unknown)
0cfd04d9 Surf's Up (prototype)
f5030c8c Surf's Up (prototype, alt)
8c68f2ae Surfer's Paradise - But Danger Below! (PAL)
dcb11f23 Surround - Chase
876d3bb5 Surround (PAL)
8c0eea30 Survival Run
8e888f3e Survival Run (prototype)
f1ad77be Swordfight
9031a479 SwordQuest - EarthWorld
425a9e41 SwordQuest - EarthWorld (PAL)
6ae46a0c SwordQuest - FireWorld
78aba21c SwordQuest - FireWorld (PAL)
ca7b4685 SwordQuest - WaterWorld
5ddd1eba Synthcart
a2a42bec Tac-Scan
8884bf8d Tac-Scan (PAL) (unknown)
84e9e475 Tank Brigade
524822ef Tank City
4adbb1f9 Tanks But No Tanks
faa839c6 Tanks War (PAL)
d63474b3 Tapeworm
16786d69 Tapeworm (PAL)
d28afb2c Tapper
676cc394 Targ (prototype)
54f602eb Target Practice
5436d567 Target Practice (alt)
15e22f06 Tarzan (prototype)
779b87e3 Task Force
468d734c Tax Avoiders
8e4df9d5 Taz (prototype 19830715)
abbdc217 Taz (prototype 19830713)
dcd3e0de Taz (prototype 1983xxxx)
e6862a1c Taz (prototype 1983xxxx, alt)
144b44eb Taz (PAL) (prototype 19830615)
5f13a336 Teddy Apple (PAL)
a0996a0d Telepathy (prototype)
3e039461 Teller-Jonglieren! (PAL)
711647f6 Tempest (prototype 19840105)
0a42515b Tennis - Le Tennis
f18534de Tennis (CCE)
5bb6bf55 Tennis (Milmar)
f61ea421 Tennis (Star Game)
fc65047c Tennis (Home Vision)
903fe56b Tennis (Zirok)
3e4bde89 Tennis (unknown)
009e3166 Tennis (PAL)
3497beb4 Tennis (PAL) (Pet Boat)
6c4c86c3 Testcart
ec389caa The Texas Chainsaw Massacre
ce5097fd Threshold
b9c25858 Threshold (PAL)
70b25fb7 Thrust+ - Platinum Edition
c6ba1bc6 Thrust+ - D.C. Edition
9e67c699 Thunderground
0d894018 Thunderground (PAL) (unknown)
b60ab310 Thwocker (prototype 19840409)
21ee7db4 Time Pilot
1f67afb5 Time Race (PAL)
c6c9a76f Time Race (PAL) (Suntek)
e5bc054d Time Warp
60163f9e Time Warp (CCE)
97dd6227 Time Warp (unknown)
328e3312 Time Warp (PAL) (unknown)
ef708c03 Title Match Pro Wrestling
a2943d1b Title Match Pro Wrestling - Pro Wrestling (PAL)
aa168aaa Tom Boy (PAL)
5d6580fc Tom Boy (unknown)
b5b5ac84 Tomarc the Barbarian
8987c473 Tomcat - The F-14 Fighter Simulator
fd8c81e5 Tooth Protectors
8f78ee32 Top Gun - Air Patrol (PAL)
2c7b86b8 Towering Inferno
21827056 Track and Field
d2cea797 Treasure Below (PAL)
b1600d79 Treasure Hunting
907f1d90 Treasure Island (PAL)
d1ce4634 Trick Shot
4d84e90b Trick Shot (PAL)
d35b22f9 TRON - Deadly Discs
1ca034ca Tuby Bird (PAL)
a02745f8 Tunnel Runner
bd2d975a Tunnel Runner (prototype)
fdfeef58 Turbo (NTSC, prototype)
8c65298a Turmoil
30bc25cf Turmoill (CCE)
849563e7 Turmoil (PAL) (unknown)
ec959bf2 Tutankham
8fbe2b84 Tutankham (PAL)
3dfee54b UFO Patrol (PAL)
25efa169 Universal Chaos
2f10950c Universal Chaos (PAL)
156e8ade Unknown Activision Game #1 (prototype 19821022)
6b0672a6 Unknown Activision Game #1 (prototype 19821029)
0748817d Unknown Universal Game (prototype)
c04c2b58 Up 'n Down
c4bec521 Vanguard
df029ac5 Vanguard (CCE)
40f2636c Vanguard (VGS)
f8ca90ae Vanguard (PAL)
434b17db Vanguard (prototype)
1f0d3562 Venetian Blinds Demo
85e0ca62 Venture
67d41ca8 Venture (PAL)
7a121b8e Venture (Atari)
a2ba9f0a Venture (prototype)
606d65d5 Viagem Espacial
3df33335 Video Checkers - Checkers - Atari Video Checkers
b8176485 Video Checkers - Atari Video Checkers (PAL)
b6226a54 Video Chess
6b71b32d Video Chess (PAL)
4a6ea71c Video Chess (PAL) (unknown)
1bc8b7af Video Cube (CCE)
28fa8d77 Video Jogger
34b0b5c2 Video Life
bb1249a9 Video Life (alt)
e4bc89c4 Video Olympics - Pong Sports
cc6a454a Video Olympics (PAL)
10d95426 Video Pinball - Arcade Pinball
49249eb3 Video Pinball (PAL)
09904bbe Video Pinball (PAL) (unknown)
77b8b0d1 Video Reflex
06fa6eaf Volleyball (Digitel)
71c5e30c Volleyball (Milmar)
428ccf6f Volleyball (Robby)
95f8cbed Volleyball (PAL) (Quelle)
d32ef4ac Vom Himmel durch die Hoelle (PAL)
2d07ed77 Wabbit
da8e49fb Walker (PAL)
d5e7f8d8 Walker (PAL) (alt)
9ac6a295 Wall Ball
727408cd Wall Break (PAL)
3855dad6 Wall Break (unknown)
0427d55e Wall Defender (PAL)
6841d2a7 Wall-Defender
bb47d5af War 2000 (PAL)
cf174b57 Warlords
1d35687b Warlords (PAL)
6531d4e1 Warplock
faf0700d Warplock (PAL)
dc1d3627 Weltraumtunnel (PAL)
f7729f85 Westward Ho (PAL)
cfebef9e Wing War (PAL)
dd0aa66f Wings (prototype 19831010)
5e89b8af Wings (prototype 19830603)
ddff6850 Winter Games
964ff099 Winter Games (PAL)
a0bcc502 Wizard (prototype)
c1538490 Wizard (prototype, alt)
926f6f11 Wizard of Wor
087afe6e Wizard of Wor (PAL)
3b242fe5 Wizard of Wor (prototype)
a11eeeab Word Zapper
d57fe17f Word Zapper (unknown)
90adf7fa Word Zapper (PAL) (unknown)
77975baa Words-Attack (PAL) (prototype)
dcc36508 World End (PAL)
97b83a54 Worm War I
dcb61a59 Worm War I (CCE)
a68a5f1f Worm War I (PAL) (unknown)
eef374c2 X'Mission (PAL)
91659af1 X-Man
6c23c60b X-Man (PAL)
f875c406 Xenophobe
3835c5c1 Xenophobe (PAL)
f5802a6c Xevious (prototype 19840118)
2ef09f4a Xevious (prototype 19830802)
d6867b22 Xevious (prototype 19830525)
8bd51ecc Xevious (CCE)
dfa1c825 Yars' Revenge
317f7d0c Yars' Revenge (PAL)
ce11177a Yars' Revenge (prototype, 09-01-81)
4e19ab22 The Year 1999 (PAL)
42a76f54 Z-Tack
265aa87f Zaxxon
e8785b76 Zaxxon (PAL)
ae15c45d Zoo Keeper Sounds (prototype)
bed37e4f CompuMate (PAL)
bbe1f661 CompuMate
2f7b6112 Boulder Dash (demo v2)
9ba60c62 Boulder Dash (demo v1)
c1da7d3b Stella's Stocking 2008
4eb739ab Stay Frosty 2 (NTSC)
fd850bd6 Stay Frosty 2 (NTSC, demo)
7b495dc3 Stay Frosty 2 (PAL)
b47582f3 Stay Frosty 2 (PAL, demo)
c5d8eb83 Space Rocks (RC7, NTSC)
133cb923 Space Rocks (RC7, PAL)
04d0f558 Frantic (20140305, NTSC)
""") }

internal val a5200Titles: Map<Long, String> by lazy { titles("""
0de2db48 5200 Menu (prototype)
35484751 A.E. (prototype)
f43e7cd0 The Activision Decathlon
38480891 Asteroids (prototype)
4019ecec Astro Chase
18417ada Astro Grover (prototype)
94d97d14 Ballblazer
b3b8e314 Battlezone (prototype)
9bae58dc Beamrider
be3cd348 Berzerk
ed47b0d8 Black Belt (prototype)
c8f9c094 Blaster (prototype)
0624e6e7 Blue-Print
cedcd5d9 Bosconian 5200 - Star Destroyer (Ultimate Version)
7873c6dd Bounty Bob Strikes Back!
04807705 Buck Rogers - Planet of Zoom
536a70fe Centipede
9ad53bbc Choplifter!
f1f42bbd Congo Bongo
fd541c80 Countermeasure
4b910461 David Crane's Pitfall II - Lost Caverns
bd52623b Defender
6a687f9c Dig Dug
460def2d The Dreadnaught Factor
d3bd3221 Final Legacy (prototype)
04b299a4 Frisky Tom (prototype)
ae7e3444 Frogger
0af19345 Frogger II: Threeedeep!
3ef4a23f Galaxian
e955db74 Gorf
063ec2c4 Gremlins
cfd4a7f9 Gyruss
18a73af3 H.E.R.O.
d9ae4518 James Bond
bfd30c01 Joust
59983c40 Jr Pacman (prototype)
2c676662 Jungle Hunt
ee702214 K-Razy Shoot Out
420f5d0b Kaboom!
ecfa624f Kangaroo
8fe3bb2c Keystone Kapers
83517703 The Last Starfighter (prototype)
84df4925 Looney Tunes Hotel (prototype)
873742f1 Mario Bros.
9fb13411 Meebzork (prototype)
240a1e1a MegaMania
ab8e035b Meteorites
931a454a Microgammon SB (prototype)
969cfe1a Millipede (prototype)
7df1adfb Miner 2049er
c597c087 Miniature Golf (prototype)
44d3ff6f Missile Command
2a640143 Montezuma's Revenge
d0b2f285 Moon Patrol
0f24243c Mountain King
aa55f9be Mr. Do!'s Castle
752f5efd Ms. Pac-Man
8873ef51 Pac-Man
e4f8ba8c Pengo
b2887833 Pitfall!
abc2d1e4 Pole Position
15b7b5ef Pole Position (prototype 133-05)
a18a9a40 Popeye
3fe4a401 Q*bert
aea6d2c2 Qix
b5f3402b Quest for Quintana Roo
44166592 RealSports Baseball
dd217276 RealSports Basketball (19831216)
c90196fa RealSports Basketball (prototype, 19831031)
0f996184 RealSports Basketball (prototype, 19821105)
4336c2cc RealSports Football
ecbd1853 RealSports Soccer
10f33c90 RealSports Tennis
762c591b Rescue on Fractalus!
09fc7648 River Raid
a97606ab Road Runner (prototype)
4252abd9 Robotron: 2084
b68d61e8 Space Dungeon
de5c354a Space Invaders
387365dc Space Shuttle - A Journey Into Space
3c311303 Spitfire (prototype)
73b5b6fb Sport Goofy (prototype)
7d819a9f Star Raiders
69f23548 Star Trek
0675f0a5 Star Wars - Return of the Jedi - Death Star Battle
75f566df Star Wars - The Arcade Game
1d1cee27 Stargate (prototype)
a0642110 Super Breakout
97debcd2 Super Cobra
0a4ddb1e Super Pac-Man (prototype)
1187342f Tempest (prototype)
0ba22ece Track and Field (prototype)
caaea0a4 Vanguard
d6f7ddfd Wizard of Wor
b8faaec3 Xari Arena (prototype)
382634dc Xevious (prototype)
f47bc091 Yellow Sub Demo
741746d1 Zaxxon
da228530 Zenji
2959d827 Zone Ranger
28278cd6 PAM: Pete's Test (USA)
e8b130c4 PAM Diag 2.0
ce07d9ad Atari PAM Diagnostics (rev 2.3)
7ea86e87 Atari PAM Final System Test (rev 1.0)
3bd5fdd6 Boogie (Demo)
7c988054 Castle Blast
d50e4061 Castle Crisis
917be656 Koffi: Yellow Kopter
a6400e17 5200 Tempest
""") }

internal val a7800Titles: Map<Long, String> by lazy { titles("""
3fbe74ce 7800 Dev. Card
a1eaa7c1 7800 Pro System Diagnostic Test (v1.0)
729dd769 7800 Pro System Diagnostic Test (prototype)
05a2b94c Ace of Aces (NTSC)
20c5db80 Ace of Aces (PAL)
c8849d36 Alien Brigade (NTSC)
6a19f0fe Alien Brigade (PAL)
08eb2b5a Armor Attack II
dfb93f40 Asteroids (NTSC)
56239d62 Asteroids Deluxe (NTSC)
ab72ea89 Asteroids Deluxe (PAL)
ff6dd806 Astro Blaster (NTSC)
d18640f0 Astro Fighter (NTSC)
a4c4808b Ballblazer (NTSC)
aff85565 Ballblazer (PAL)
ed0a587d Barnyard Blaster (NTSC)
68d48fdc Baseball (PAL)
7873b949 Beef Drop (NTSC, added POKEY Chip)
d44622b3 Bentley Bear's Crystal Quest (NTSC)
3124b41c b*nQ (NTSC)
c8b9d7b5 Basketbrawl (NTSC)
a4265d4b Basketbrawl (PAL)
020efe25 Centipede (NTSC)
33f8a8f6 Centipede (PAL)
419bff61 Choplifter! (NTSC)
cd1a98c5 Commando (NTSC)
7c211612 Commando (PAL)
e645fd1f Crack'ed (NTSC)
50fd19cb Crack'ed (PAL)
5049e4be Crazy Otto (NTSC, Ms. Pac-Man hack)
5637c44a Crazy Otto (PAL, Ms. Pac-Man hack)
366777f1 Dark Chambers (NTSC)
c93a563e Dark Chambers (PAL)
372ae19b Desert Falcon (NTSC)
c5149ef4 Desert Falcon (NTSC, alternate)
a56ff7ea Desert Falcon (PAL)
50cb13f3 Dig Dug (NTSC)
efab7077 Dig Dug (PAL)
72bd4bfd Donkey Kong (NTSC)
7ea09c07 Donkey Kong (PAL)
8aacf980 Donkey Kong Jr. (NTSC)
b367966e Donkey Kong Jr. (PAL)
f20773d5 Double Dragon (NTSC)
4d634bf5 Double Dragon (PAL)
63d1c7c1 F-18 Hornet (NTSC)
e5d714b0 F-18 Hornet (PAL)
67ebf1ed FailSafe (NTSC)
56ac5864 FailSafe (PAL)
a44df354 Fatal Run (NTSC)
2a0a93be Fatal Run (PAL)
720ebc74 Fight Night (NTSC)
64d9c4be Fight Night (PAL)
e64a5cde Food Fight (NTSC)
c64549ec Food Fight (PAL)
224b93d4 Froggie
1a0a3eb3 Galaga (NTSC)
715e1a2f GATO (NTSC, prototype, 198801xx)
0f2f66f8 GATO (NTSC, prototype, 198712xx)
3796705f GATO (NTSC, prototype, 198711xx)
15de2327 GATO (NTSC, prototype, 19870727)
9fa0fbda GATO (NTSC, prototype, 19870623)
40b629a1 GATO (NTSC, prototype, 19870611)
b05cf8d2 GATO (NTSC, prototype, 19870523)
e51eb3bc GATO (NTSC, prototype, 19870424)
8560a801 Hangly-Man (NTSC)
5999a36e Hat Trick (NTSC)
938b753e Hat Trick (PAL)
8a6c1f15 Ikari Warriors (NTSC)
cb621cdc Ikari Warriors (PAL)
3b1f2f47 Impossible Mission (NTSC)
c4b61d17 Impossible Mission (NTSC, bug-fix)
994af6e0 Impossible Mission (PAL)
0818d8cd Jinks (NTSC)
9207ed3b Jinks (PAL)
0198aed4 Jr. Pac-Man (NTSC)
2c430bce Joust (NTSC)
9b3be616 Joust (PAL)
3a935531 K.C. Munchkin!
6c8d9e68 Karateka (PAL)
f26621e3 Klax (NTSC, prototype)
297899bb Kung-Fu Master (NTSC)
c1531fc4 Kung-Fu Master (PAL)
795bd49f Mario Bros. (NTSC)
efad3d9d Mario Bros. (PAL)
aba91829 Mat Mania Challenge (NTSC)
065f3873 Mat Mania Challenge (PAL)
cf21d9ac Mean 18 (NTSC)
3cec4be8 Mean 18 (PAL)
4a8f2171 Meltdown (NTSC)
177fc850 Meltdown (PAL)
1a6b1e88 Meteor Shower (NTSC)
ea240bf3 Meteor Shower (PAL)
ff7a4c60 Missing In Action (prototype)
187ec84e Midnight Mutants (NTSC)
7ca6d521 Midnight Mutants (PAL)
1e85a87f Moon Cresta (NTSC)
80ac3695 Moon Cresta (PAL)
1e219482 Motor Psycho (NTSC)
38bb45ba Motor Psycho (PAL)
b4557dd7 Ms. Pac-Attack (NTSC)
e42fc700 Ms. Pac-Man (NTSC)
8421033a Ms. Pac-Man (PAL)
cb48e8dc Ninja Golf (NTSC)
2b5382b7 Ninja Golf (PAL)
7a628295 One On One (PAL)
f33d4dfa Pete Rose Baseball (NTSC)
d5d08d7e Pac-Man (NTSC)
4baeac35 Ultra Pac-Man (NTSC)
553ea894 Pac-Man Collection! (NTSC)
74517c71 Pac-Man Collection! (PAL)
e2dc056e Pac-Man Plus (NTSC)
1b3dd167 Pac-Pollux (NTSC)
a5e75537 Pit Fighter (prototype)
4e3b9e64 Planet Smashers (NTSC)
95dc7e96 Planet Smashers (PAL)
2f211f7f Plutos (prototype)
a85fb962 Pole Position II (NTSC)
d751c7a6 Pole Position II (PAL)
d2876ee2 Rampage (NTSC)
e8c2a662 Rampart (prototype)
9a74fbf2 Rescue on Fractalus (NTSC, prototype)
7a4d622c Read RIOT
ab65a41d Rip-Off (NTSC)
b1c8d47d Rip-Off (PAL)
cb22305d Robotron: 2084 (NTSC)
b1508030 RealSports Baseball (NTSC)
30d641ff Santa Simon (NTSC)
ea42ff6e Scramble (NTSC)
5cc8c34f Scrapyard Dog (NTSC)
46dd9662 Scrapyard Dog (PAL)
47340df9 Sentinel (PAL)
65ae616e Sirius (prototype)
ef2d2560 Space Duel (NTSC)
0e6a8443 Space Duel (PAL)
9c3086eb Space Invader (NTSC)
90d7aad3 Space Invader (PAL)
67c8af57 Star Wars 7800 (NTSC, hack)
8678f1c0 Star Wars 7800 (PAL, hack)
65c6df3f Summer Games (NTSC)
71846500 Super Huey (NTSC)
6b27ea2c Super Huey (PAL)
415a28ad Super Pac-Man (NTSC)
e920a2dc Super Pac-Man (PAL)
13b68650 Super Skateboardin' (NTSC)
8f167ba9 Super Skateboardin' (PAL)
db91b181 Tank Command (NTSC)
bc23c57b Title Match Pro Wrestling (NTSC)
16b54d5b Title Match Pro Wrestling (PAL)
513cb9ee Tomcat - The F-14 Fighter Simulator (NTSC)
b01205bf Tomcat - The F-14 Fighter Simulator (PAL)
aae12695 Touchdown Football (NTSC)
4407ba04 Tower Toppler (NTSC)
0f87fd7b Tower Toppler (PAL)
ccdc2dbf Wasp!
930b30df Water Ski (NTSC)
8981b531 Winter Games (NTSC)
cf648e88 Winter Games (NTSC, older?)
39296da2 Worm!
5fd9a141 Xenophobe (NTSC)
cf0e44f1 Xenophobe (PAL)
75fc124f Xevious (NTSC)
435a9a89 Xevious (PAL)
9be408d3 High Score Cartridge
9f6c0600 Donkey Kong (PAL, demo, XM enhanced, V1.2)
8b06bb4b Donkey Kong (NTSC, demo, XM enhanced, V1.2)
6510b674 Donkey Kong (PAL, demo, XM enhanced, V1.2, for ProSystem Emulator)
2c67fea7 Donkey Kong (NTSC, demo, XM enhanced, V1.2, for ProSystem Emulator)
d362712e Donkey Kong (PAL, demo, XM enhanced, older)
6e170055 Donkey Kong (NTSC, demo, XM enhanced, older)
fd503bd4 Donkey Kong (PAL/NTSC, demo, XM enhanced, older, for CC2 board)
1e4593db Aerial
bfce8dee AntiAir
d581ef7b Ascend
b89e3605 Awass
a4199a30 Battlot
7b3dfd62 Bootskell
7419e768 Cacorm
885c29af Cavit
59677a47 Cracky
45cca116 Guntus
2a0d1e6b Hopman
a0a0da0c Impetus
d34fd674 Lift
47be8090 Mazy
499de304 Mazy 2
5d3babdc Mieyen
993046ed Neuras
b223e461 Osotos
056c6d48 Ruptus
716476ed Svellas
ad176c55 Yewdow
""") }

internal val pv1000Titles: Map<Long, String> by lazy { titles("""
bd6edc48 Pooyan
cdffc2cd Super Cobra
a0b606d8 Tutankham
c82628cc Amidar
a94f02fa Dig Dug
2a0d4ad9 Warp & Warp
a3aef98d Turpin
9ee981ab Pachinko - UFO
84986255 Fighting Bug
23547111 Space Panic
43a13e99 Naughty Boy
8e7fb358 Dirty Chameleon
0d2f829c Excite Mahjong
9d3ddb26 Aerial
1478db1a AntiAir
f9f52261 Ascend
48c78955 Battlot
8e3222fe Bootskell
adfdaf22 Cacorm
e393d6db Cavit
8abdb1f5 Cracky
8cfe7310 Guntus
6f72e9ff Hopman
59a507c5 Lift
a7aea98b Mazy
208817d1 Neuras
629ba7e5 Osotos
f616befc Ruptus
a9c8b257 Yewdow
c5fbd695 Mieyen
6e6f9694 Mazy2
5e36a9dc SwordWork
""") }

internal val channelfTitles: Map<Long, String> by lazy { titles("""
42727ad5 Democart 1
44cf1d89 Democart 2
ff4768b0 Tic-Tac-Toe / Shooting Gallery / Doodle / Quadra-Doodle
7124dc59 Muehle / Tontauben-Schiessen / Kreatives Malspiel / Videoscope (Germany)
1570934b Desert Fox / Shooting Gallery
e98d4456 Video Blackjack
5357c5f6 Spitfire
0a728afc Spitfire (prototype)
22ef49e8 Space War
bb4c24a2 Math Quiz 1
4aa7ea97 Math Quiz 2
24da0529 Magic Numbers / Mind Reader / Nim
6a64dda3 Drag Race
4d42b296 Maze / Jailbreak / Blind-man's-bluff / Trailblazer
0a948b61 Maze / Jailbreak / Blind-man's-bluff / Trailblazer (alt)
a1731b52 Backgammon / Acey-Deucey
01129bcd Baseball
38241e4f Robot War / Torpedo Alley
7f62a23c Robot War (prototype)
dbdc56bf Sonar Search
104b5e18 Memory Match 1 & 2
e3c1811c Dodge It
c610b330 Pinball Challenge
7cadf0fd Pinball Challenge (alt)
9238d6ce Hangman
3a386e79 Ordtävling (Sweden)
87752425 Rat' Mal (Germany)
fdae7044 Checkers
65fdfe49 Video Whizball
04fb6dce Schach (Germany)
94322c79 Bowling
b7eabd08 Slot Machine
c8ef3410 Galactic Space Wars / Lunar Lander
a61258a8 Galactic Space Wars (prototype)
a1ae99be Pro Football
7e5dafea Football (prototype)
5aa30c12 Casino Poker
619fcc00 Draw Poker (prototype)
85e00865 Alien Invasion
da351c39 Werbetextcassette
3fa2d4eb Color Organ (prototype)
a1ecbd58 Channel F Multi-Cart (final)
ad4ebe3f Channel F Multi-Cart (older)
""") }
internal val intvTitles: Map<Long, String> by lazy { titles("""
b91488e2 4-Tris (download version)
a60e25fc ABPA Backgammon
9d4355aa Advanced Dungeons & Dragons
b472c719 Advanced Dungeons & Dragons - Tower of Mystery (unreleased)
16c3b62f Advanced Dungeons & Dragons - Treasure of Tarmin
11c3bcfa Adventure (prototype)
5a144835 Adventures of TRON (unreleased)
2c668249 Air Strike (prototype)
b45633cf All Star Major League Baseball (prototype)
6f91fbc1 Armor Battle
fab2992c AstroSmash
00be8bba AstroSmash - Meteor (hacked?)
d0f83698 AstroSmash Competition
13ff363c Atlantis
b35c1101 Auto Racing
8ad19ab3 B-17 Bomber
eaf650cc Beamrider
c047d487 Beauty & the Beast
b03f739b Blockade Runner
515e1d7e Body Slam Super Pro Wrestling
32697b72 Bomb Squad
ab87c16f Boxing
9f85015b Brickout! (unreleased)
999cceed Bump 'n' Jump
43806375 BurgerTime!
fa492bbd Buzz Bombers
43870908 Carnival
d5363b8c Centipede
4cc46a04 Championship Tennis
36e1d858 Checkers
0bf464c6 Chip Shot: Super Pro Golf
47fdd8a8 Choplifter! (prototype)
3289c8ba Commando
4b23a757 Congo Bongo
e1ee408f Crazy Clones (unfinished)
6802b191 Deep Pockets: Super Pro Pool and Billiards (unreleased)
d8f99aa2 Defender
5e6a8cd8 Demon Attack
c99e7554 Demonstration Cartridge (blue)
a3acd160 Demonstration Cartridge (green)
0487675c Demonstration Cartridge (red)
159af7f7 Dig Dug
13ee56f1 Diner
c30f61c0 Donkey Kong
ef1bec41 Donkey Kong Arcade
6df61a9f Donkey Kong Jr
84bedcc1 Dracula
af8718a1 Dragonfire
54a3fc11 Electric Company: Math Fun
c9eaacab Electric Company: Word Fun
ea790a06 Entertainment Computer System
4221ede7 Fathom
30e2819b Flintstones Keyboard Fun (unreleased)
37222762 Frog Bog
d27495e9 Frogger
ce8fc699 Game Factory (unreleased)
dbca82c5 Go for the Gold! (prototype)
291ac826 Grid Shock (prototype)
20ace89d Happy Holidays: Easter Eggcitement (prototype)
e221808c Happy Holidays: Santa's Helper (prototype)
4830f720 Happy Holidays: Trick or Treat (prototype)
4b8c5932 Happy Trails
b5c7f25d Horse Racing
ff83ff80 Hover Force
b021ed7b Hover Force 3D (unreleased)
a3147630 Hypnotic Lights (prototype)
4f3e3f69 Ice Trek
851f3ccb Illusions (unreleased)
7217ca7b IMI Test Cartridge
6a02c7e8 International Demonstration Cartridge
7899e5ba Istar
9db7197e King of the Mountain (fixed?)
4422868e King of the Mountain (unreleased)
8c9819a2 Kool-Aid Man
a6840736 Lady Bug
3825c25b Land Battle (unreleased)
604611c0 Las Vegas Poker & Blackjack
48d74d3c Las Vegas Roulette
b4287b95 League of Light (prototype)
75ee64f6 League of Light (prototype, alt 2)
19360442 League of Light (prototype, alt)
2c5fd5fa Learning Fun I: Math Master Factor Fun
632f6adf Learning Fun II: Word Wizard Memory Fun
04977992 Lock 'n' Chase
5c7e9848 Lock 'n' Chase (later version)
6b6e80ee Loco-Motion
f3b0c759 Magic Carousel (prototype)
dab36628 Major League Baseball
bab638f2 Masters of the Universe II (prototype)
573b9b6d Masters of the Universe: The Power of He-Man
ff68aa22 Melody Blaster
e806ad91 Microsurgeon
9d57498f Mind Strike!
a9f1d874 Minehunter (download version)
94096229 Minehunter (download version, alt?)
bd731e3c Minotaur (prototype)
6746607b Minotaur (prototype, v1.1)
5a4ce519 Minotaur (prototype, v2)
11fb9974 Mission X
5f6e1af6 Motocross
6b5ea9c4 Mountain Madness Super Pro Skiing
598662f2 Mouse Trap
0b50a367 Mr. Basic Meets Bits 'n Bytes
3b636837 Ms. Pac-Man
bd8a6569 MTE-201 Test Cartridge
2a77a2fa Mystic Castle (prototype)
dbab54ca NASL Soccer
81e7fb8c NBA Basketball
4b91cf16 NFL Football
76564a13 NHL Hockey
7334cd44 Night Stalker
5ee2cc2a Nova Blast
e5d1a8d2 Number Jumble (unreleased)
a21c31c3 Pac-Man (Atarisoft)
6e4e8eb4 Pac-Man (INTV)
869b4372 Party Line: Blow Out (unreleased)
4728c3bd Party Line: Blow Out (unreleased, alt)
b6a3d4de Party Line: Hard Hat (unreleased)
f8ef3e5a Party Line: Space Cadet (unreleased)
169e3584 PBA Bowling
ff87faec PGA Golf
d7c5849c Pinball
9c75efcc Pitfall!
bb939881 Pole Position
c51464e0 Popeye
d8c9856a Q*bert
f69cbc9f Quest
c7bb1b0e Reversi
8910c37a River Raid
95466ad3 River Raid (prototype)
243b0812 Robot Rubble (prototype)
7473916d Robot Rubble (prototype, v1)
a5e28783 Robot Rubble (prototype, v2)
867f1941 Rocky & Bullwinckle (unreleased)
0458a491 Royal Dealer
47aa7977 Safecracker
6e0882e7 SameGame & Robots (download version)
23dc808d Scarfinger (unfinished)
e9e3f60d Scooby Doo's Maze Chase
99ae29a9 Sea Battle
e0f0d3da Sewer Sam
2a4c761d Shark! Shark!
ff7cb79e Sharp Shot
800b572f Slam Dunk Super Pro Basketball
ba68ff28 Slap Shot Super Pro Hockey
8f959a6e Snafu
e73a1e6a Soccer 2 (prototype)
e8b8eba5 Space Armada
f95504e0 Space Battle
4542d593 Space Cunt
39d3b895 Space Hawk
bb175383 Space Patrol Teaser Edition
e98b9163 Space Shuttle (prototype)
3784dc52 Space Spartans
a95021fc Spiker! Super Pro Volleyball
b745c1ca Stadium Mud Buggies
2deacd15 Stampede
72e11fca Star Strike
d5b0135a Star Wars: The Empire Strikes Back
66d396c0 Stonix (download version)
3d9949ea Sub Hunt
b6589e67 Super Chef BT
7c32c9b8 Super Cobra
16bfb8eb Super Pro Decathlon
32076e9d Super Pro Football
51b82eb7 Super Soccer (unreleased)
15e88fce Swords & Serpents
1ecdd51b Tag Along Todd (unfinished)
1f584a69 Takeover (unreleased)
03e9e62e Tennis
3b99b889 The Dreadnaught Factor
bf4d0e9b The Dreadnaught Factor (prototype)
ee5f1be2 The Jetsons - Ways With Words
f3df94e0 Thin Ice
d6495910 Thin Ice (prototype)
c1f1ca74 Thunder Castle
d1d352a0 Tower of Doom
1ac989e2 Triple Action
95f97c59 Triple Challenge
ca447bbd TRON Deadly Discs
7a558cf5 TRON Maze-A-Tron
07fb9435 TRON Solar Sailer
6f23a741 Tropical Trouble
734f3260 Truckin'
275f3512 Turbo
6fa698b3 Tutankham
f093e801 U.S. Ski Team Skiing
752fd927 USCF Chess
f9e0789e Utopia
a4a20354 Vectron
6efa67b2 Venture
f1ed7d27 White Water!
15d9d27a World Cup Football
c2063c08 World Series Major League Baseball
24b667b9 Worm Whomper
752b73dd Yogi's Frustration (unreleased)
15c65dc5 Zaxxon
01efa214 ZZZZZ! Spina the Bee
""") }
internal val scvTitles: Map<Long, String> by lazy { titles("""
2dbdb166 Astro Wars - Invader from Space
34781de1 Astro Wars II - Battle in Galaxy
ca965c2b BASIC Nyuumon
e045884c Boulder Dash
ea55faed Comic Circus
f6395385 Doraemon
ea251664 Dragon Ball - Dragon Dai Hikyou
5971940f Dragon Slayer
72dd6031 Elevator Fight
16d7eb4a Lupin III
605829bb Mappy
b2457990 Milky Princess
b0ffc6e2 Miner 2049er
5e6a4caf Nebula
efb4bdcd Nebula (alt)
5480f522 Nekketsu Kung Fu Road / Kung Fu Road
cb69903d Pole Position II
cc4fb04d Pop & Chips
5b1fb2a8 Professional Wrestling
4107f03a Punch Boy
d3d9106c Real Graphic Mahjongg
84005c4c Shougi Nyuumon
f49f2085 Sky Kid
88d3c080 Star Speeder
56f1c473 Super Baseball
0c0581c9 Super Golf
6e7e01b5 Super Sansuu Puter
8283907c Super Soccer
590eeefd Super Soccer (alt)
7f873bfa Ton Ton Ball
9d9b29db Wheelie Racer
3ac28fe0 Y² Monster Land
""") }
internal val gamepockTitles: Map<Long, String> by lazy { titles("""
c008102c 1st Pokekon Demo
b0fd260f Astro Bomber
cfb3291b Block Maze
5c3eed48 Pokekon Mahjongg
1c461f91 Pokekon Reversi
5d6f7819 Sokoban: Store Keepers
""") }
internal val gamecomTitles: Map<Long, String> by lazy { titles("""
b336e530 Batman & Robin
eec4e8e3 Castlevania - Symphony of the Night (prototype)
1a041ff0 Centipede
884568d1 Duke Nukem 3D
061e943f Fighters Megamix
10e4c5cd Frogger
7e721a84 Game.com Internet
75d3c8d8 Henry - Match the Sounds Memory Game
845ed281 Indy 500
8c512912 Jeopardy!
496efa62 Lights Out
d6a65a07 Monopoly
bd29c844 Mortal Kombat Trilogy
0e018f6a Quiz Wiz - Cyber Trivia
0984c7f5 Resident Evil 2
4d4ad909 Scrabble
8b4a63f9 Sonic Jam
b422c5f8 The Lost World - Jurassic Park
e7fb8fd9 Tiger Casino
4c13e65b Tiger Web Link
048347a0 Wheel of Fortune
b91e2e32 Wheel of Fortune 2
f894065d Williams Arcade Classics
""") }

internal val jaguarTitles: Map<Long, String> by lazy { titles("""
40e1a1d0 Air Cars
dc187f82 Alien vs Predator
199b9d83 Arena Football '95
e28756de Atari Karts
cd5bf827 Attack of the Mutant Penguins
aea9d831 Barkley Shut Up and Jam!
5f2c2774 Battle Sphere
67f9ab3a Battle Sphere Gold
b5604d40 Breakout 2000
91095dd3 Brett Hull NHL Hockey
bcb1a4bf Brutal Sports Series: Football
2e17d5da Bubsy in Fractured Furry Tales
bda405c6 Cannon Fodder
fa7775ae Checkered Flag
eee8d61d Club Drive
ecf854e7 Cybermorph (rev. B)
bde67498 Cybermorph (rev. A)
27594c6a Defender 2000
5e2cdbc0 Doom
348e6449 Double Dragon V - The Shadow Falls
8fea5ab0 Dragon - The Bruce Lee Story
0ec5369d Evolution - Dino Dudes
3615af6a Fever Pitch Soccer
b14c4753 Fight for Life
c6c7ba62 Fight for Life (alt)
de55dcc7 Flashback - The Quest for Identity
892bc67c Flip Out!
4899628f Hover Strike
f0360db3 Hyper Force
97eb4651 I-War
08f15576 Iron Soldier (v1.04)
d6c19e34 Iron Soldier 2
0957a072 Kasumi Ninja
fdf37f47 Memory Track
da9c4162 Missile Command 3D
0ac83d77 NBA Jam T.E. - Tournament Edition
7168b143 Phase Zero
5cff14ab Pinball Fantasies
817a2273 Pitfall - The Mayan Adventure
1660f070 Power Drive Rally
1a20c5c4 Protector
a56d0798 Protector - Special Edition
31812799 Raiden (rev. A)
0509c85e Raiden
a9f8a00e Rayman
5b6bb205 Ruiner Pinball
5a101212 Sensible Soccer: International Edition
3c044941 Skyhammer
42a13ec5 Soccer Kid
732ffab6 Soccer Kid (re-release)
9e265a6e Soccer Kid (re-release, hacked)
d821f5eb Space War 2000
45aa46ba Space War 2000 (prototype)
f7cfe6e6 Speedster II (6.02C)
6f8b2547 Super Burnout
ec22f572 SuperCross 3D
58272540 Syndicate
6b2b95ad Tempest 2000
47ebc158 Theme Park
f4acbb04 Tiny Toon Adventures (prototype, ver. 1)
c654681b Total Carnage
83a3fb5d Towers II - Plight of the Stargazer
1e451446 Trevor McFur in the Crescent Galaxy (rev. A)
95143668 Trevor McFur in the Crescent Galaxy
38a130ed Troy Aikman NFL Football
0f6a1c2c Ultra Vortek
a27823d8 Ultra Vortek (v0.94, prototype)
c9608717 Val d'Isère Skiing and Snowboarding
14915f20 White Men Can't Jump
e91bd644 Wolfenstein 3D
6eb774eb Worms
61c7eec0 Zero 5
8975f48b Zool 2
c5562581 Zoop!
52c996e0 Atari Karts (prototype)
3a3b1fd2 Barkley Shut Up and Jam! (prototype)
a4b819e4 Brett Hull NHL Hockey (prototype)
20dbff9f Breakout 2000 (prototype, xx0327)
9eb389f9 Cybermorph (prototype)
7733f701 Jack Nicklaus Cyber Golf examples (prototype, v0.01, 19940704)
e20f0eef Cyber Golf (prototype)
be5e9ef1 Cyber Golf (prototype, alt)
952d07f0 Defender 2000 (prototype)
036a25e6 Fight for Life (prototype, xx0907)
59458199 Fight for Life (prototype, xx0322)
74bdcb91 Gorf 2000 (demo)
5810cadb Missile Command VR
254dd949 Rayman (prototype)
bb06d3c6 Thea Realm Fighters (prototype, v2)
85be7e07 Thea Realm Fighters (prototype, v1)
4e77a83c Tiny Toon Adventures: Plucky Duck in Hollywood Hijinks (prototype)
9aaf8efd Ultimate Brain Games (prototype)
a84955ba Beebris
343c3010 Degz
acfceabd Downfall
499429b2 Expressway
d5be4e16 Full Circle: Rocketeer
a00c6406 Project One
d1bc114e Rocks Off!
85919165 SuperFly DX (v1.1)
f7756a03 Tripper Getem
""") }


internal val atariLynxTitles: Map<Long, String> by lazy { titles("""
f6fb48fb A.P.B. (Europe, USA)
540e9bb7 Alien vs Predator (USA, prototype)
0483cd2a Awesome Golf (Europe, USA)
3943c116 Baseball Heroes (Europe, USA)
4161bb4a Basketbrawl (Europe, USA)
277f82c2 Batman Returns (Europe, USA)
779faece Battle Wheels (Europe, USA)
30fee726 Battlezone 2000 (Europe, USA)
143a313e Bill & Ted's Excellent Adventure (Europe, USA)
3cd75df3 Block Out (Europe, USA)
bfe36525 Blue Lightning (USA, demo)
daf587b1 Blue Lightning (Europe, USA)
333daece Bubble Trouble (Europe, USA)
f8158766 Cabal (prototype)
a08f0b59 California Games (Europe, USA)
97501709 Centipede (USA, prototype)
19c5a7a5 Checkered Flag (Europe, USA)
6a5f53ed Chip's Challenge (Europe, USA)
aec474c8 Crystal Mines II (Europe, USA)
122ec861 Crystal Mines II - Buried Treasure (Europe, USA)
99729395 Daemonsgate (USA, prototype)
ef529ed4 Daemonsgate (USA, prototype, alt)
b9ac1fe5 Desert Strike - Return to the Gulf (Europe, USA)
50386cfa Dinolympics (Europe, USA)
d565fbb7 Dirty Larry - Renegade Cop (Europe, USA)
fbfc0f05 Double Dragon (Europe, USA)
33bb74c7 Dracula the Undead (Europe, USA)
bd97116b Electrocop (Europe, USA)
f83397f9 European Soccer Challenge (Europe, USA)
ae8c70f0 Advanced Dungeons & Dragons - Eye of the Beholder (USA, prototype)
6bceaa9c Advanced Dungeons & Dragons - Eye of the Beholder (USA, prototype, early)
9034ee27 Fat Bobby (Europe, USA)
7e4b5945 The Fidelity Ultimate Chess Challenge (Europe, USA)
68b0a428 Friendly (prototype)
ff9e0126 Full Court Press (prototype)
494cc568 Gates of Zendocon (Europe, USA)
7f0ec7ad Gauntlet - The Third Encounter (Europe, USA)
bd4bf2b0 Geoduel (prototype)
d20a85fc Gordo 106 - The Mutated Lab Monkey (Europe, USA)
8f0e72c6 Guardians Storm Over Doria (prototype)
0e335aa8 Guardians Storm Over Doria (prototype, alt)
6df63834 Hard Drivin' (Europe, USA)
e8b45707 Hockey (Europe, USA)
e3041c6c Hydra (Europe, USA)
5cf8bbf0 Ishido - The Way of Stones (Europe, USA)
2455b6cf Jimmy Connors' Tennis (Europe, USA)
5dba792a Joust (Europe, USA)
a53649f1 Klax (Europe, USA)
4d5d94f4 Klax (prototype)
bed5ba2b Krazy Ace - Miniature Golf (Europe, USA)
cd1bd405 Kung Food (Europe, USA)
39b9b8cc Lemmings (Europe, USA)
0271b6e9 Lexis (Europe, USA)
b1c25ef1 Loopz (USA, prototype, 19921105)
d2b07d4d Loopz (USA, prototype, 19920916)
1091a268 Lynx Casino (Europe, USA)
aba6da3d Malibu Bikini Volleyball (Europe, USA)
c3fa0d4d Marlboro Go! (Europe, prototype)
b17a36ad Marlboro Go! (Germany, prototype)
ca7cf30b MegaPak 1 (Europe, USA)
7de3783a Ms. Pac-Man (Europe, USA)
006fd398 NFL Football (Europe, USA)
22d47d51 Ninja Gaiden (Europe, USA)
f3e3f811 Ninja Gaiden III - The Ancient Ship of Doom (Europe, USA)
f428008d Ninja Nerd (prototype)
aa50dd22 Pac-Land (Europe, USA)
4cdfbd57 Paperboy (Europe, USA)
14d38ca7 Pinball Jam (Europe, USA)
2393135f Pit-Fighter - The Ultimate Competition (Europe, USA)
e7a5a4d0 Pit-Fighter - The Ultimate Competition (prototype 19921013)
c45bcd62 Poker (France, prototype)
341c88e2 Ponx
5d1abfe7 Pounce! (prototype)
99c42034 Power Factor (Europe, USA)
b9881423 Qix (Europe, USA)
bcd10c3a Raiden (USA, CES Version, v3.0, bootleg?)
74ec2b2b Ram Cart (prototype)
b10b7c8e Rampage (Europe, USA)
139f301d Rampart (Europe, USA)
69959a3b Road Riot 4WD (USA, prototype)
bfecefc3 Road Riot 4WD (USA, prototype, alt)
6867e80c RoadBlasters (Europe, USA)
d1dff2b2 Robo-Squash (Europe, USA)
7a6049b5 Robotron: 2084 (Europe, USA)
6e7b014f Robotron: 2084 (prototype)
467f8fd9 Rolling Thunder (prototype)
67e5bdba Rygar - Legendary Warrior (Europe, USA)
8595c40b S.T.U.N. Runner (Europe, USA)
be166f3b Scrapyard Dog (Europe, USA)
eb78baa3 Shadow of the Beast (Europe, USA)
192bcd04 Shanghai (Europe, USA)
59510cb3 Spacewar (prototype)
5b2308ed Steel Talons (Europe, USA)
2da7e2a8 Super Asteroids - Missile Command (Europe, USA)
690caeb0 Super Off-Road (Europe, USA)
dfa61571 Super Skweek (Europe, USA)
13657705 Switchblade II (Europe, USA)
ae267e29 Todd's Adventures in Slime World (Europe, USA)
156a4a4c Toki (Europe, USA)
0590a9e3 Tournament Cyberball 2072 (Europe, USA)
a4b924d6 Turbo Sub (Europe, USA)
8d56828b Viking Child (Europe, USA)
6e084b3a Vindicators (prototype)
b946ba49 Warbirds (Europe, USA)
c5ebd679 Wolfman Slideshow (prototype, 19920319)
91233794 World Class Soccer (Europe, USA)
9bed736d Xenophobe (Europe, USA)
89e2a595 Xybots (Europe, USA)
a6fe24af Yastuna Vol.1 - The Alchemy of Cubes
6b09d810 Yastuna Vol.2 - The Space Incident
cb27199d Zarlor Mercenary (Europe, USA)
95a1ea09 Alpine Games
b02821fa Conquest of Zow
5598a4c9 Dragnet Sound Demo
28ada019 Lynx II Production Test Program V0.02 (prototype)
d659adf8 Lynx Othello
a0c59271 Weltenschlächter
4ea845da Zaku
b3747c71 Zaku (demo)
""") }

internal val microvisionTitles: Map<Long, String> by lazy { titles("""
b1632712 Alien Raiders
40e3327a Baseball
fd18ea6d Block Buster
460ac30e Bowling
6a4cf60b Connect Four (TMS1100 version)
bdd8660b Connect Four (8021 version)
d8ba1377 Cosmic hunter
d5dc1f7d Mindbuster
c7768d04 Star Trek: Phaser Strike
906544ea Pinball
77a8f71b Sea Duel
796660e3 Super Blockbuster
4500c1d9 Vegas Slots
475a093d MicroBird
f08ebfe3 Tetris (TMS1100 version)
1170e3e7 Tetris (8021 version)
badbd0f8 Bomber
d520ff6e Space Invaders
""") }
