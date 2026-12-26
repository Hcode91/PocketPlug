package com.hcode91.pocketplug

/** The cards of the two consoles that read them: what each is called, and the number the core knows it by (option 1). */
internal object ScanCards {
    class Group(val name: String, val cards: List<Pair<String, Int>>)

    fun forMachine(id: String): List<Group> = when (id) {
        "duelmast" -> DUEL
        "dressmtv" -> DRESS
        else -> emptyList()
    }

    private val DRESS by lazy {
        listOf(
            Group("Dress cards", ((2..24) + (26..28)).mapIndexed { i, n -> "Dress ${i + 1}" to n }),
            Group("Arrange cards (hair, jewels...)", ((29..34) + (36..40)).mapIndexed { i, n -> "Arrange ${i + 1}" to n }),
            Group("Outing cards", listOf("Rose garden" to 41, "Terrace" to 42, "Castle steps" to 43)),
        )
    }

    /** by their first letter; the names as on the English cards */
    private val DUEL by lazy {
        """
37 Aqua Guard
59 Aqua Hulcus
36 Aqua Knight
100 Aqua Sniper
9 Aqua Soldier
10 Aqua Vehicle
104 Armored Walker Urherion
6 Artisan Picora
67 Astrocomet Dragon
90 Aura Blast
24 Black Feather, Shadow of Rage
28 Bloody Squito
4 Bolshack Dragon
103 Bone Assassin, the Ripper
61 Bone Spider
5 Brawler Zyler
105 Bronze-Arm Tribe
30 Burning Mane
89 Burning Power
74 Candy Drop
112 Chaos Strike
97 Chilias, the Oracle
86 Coiling Vines
115 Creeping Plague
111 Crimson Hammer
12 Crystal Memory
120 Cyber Brain
72 Dark Clown
102 Dark Raven, Shadow of Grief
114 Dark Reversal
2 Deadly Fighter Braid Claw
91 Death Smoke
55 Deathblade Beetle
70 Deathliger, Lion of Chaos
66 Dia Nork, Moonlight Guardian
107 Dimension Gate
56 Dome Shell
3 Draglide
85 Emerald Grass
34 Explosive Fighter Ucarn
98 Faerie Child
80 Fatal Attacker Horvath
29 Fear Fang
57 Fire Sweeper Burning Hellion
48 Forest Hornet
17 Frei, Vizier of Air
50 Gatling Skyterror
76 Ghost Touch
53 Gigaberos
25 Gigagiele
64 Gigargon
42 Golden Wing Striker
51 Gran Gure, Space Guardian
69 Hanusa, Radiance Elemental
95 Holy Awe
45 Hunter Fish
39 Iere, Vizier of Bullets
43 Illusionary Merfolk
79 Immortal Baron, Vorg
15 Iocant, the Oracle
101 King Coral
68 King Depthcon
14 King Ripped-Hide
18 La Ura Giga, Sky Guardian
19 Lah, Purification Enforcer
118 Laser Wing
16 Lok, Vizier of Hunting
110 Magma Gazer
62 Masked Horror, Shadow of Scorn
83 Meteosaur
38 Miele, Vizier of Lightning
106 Mighty Shouter
116 Moonlight Flash
93 Natural Snare
77 Night Master, Shadow of Decay
82 Nomad Hero Gigio
35 Onslaughter Triceps
108 Pangaea's Song
44 Phantom Fish
47 Poisonous Dahlia
33 Poisonous Mushroom
96 Rayla, Truth Enforcer
31 Red-Eye Scorpion
81 Reusol, the Oracle
99 Revolver Fish
71 Roaring Great-Horn
49 Rothus, the Traveler
21 Ruby Grass
11 Saucer-Head Shark
58 Scarlet Skyterror
65 Seamine
84 Senatine Jade Tree
22 Skeleton Soldier, the Defiled
94 Solar Ray
117 Sonic Wing
87 Spiral Gate
32 Stampeding Longhorn
41 Steel Smasher
52 Stinger Worm
7 Stonesaur
73 Storm Shell
1 Super Explosive Volcanodon
27 Swamp Worm
46 Szubs Kin, Twilight Guardian
119 Teleportation
113 Terror Pit
54 Thorny Mandra
60 Toel, Vizier of Hope
92 Tornado Flame
63 Tower Shell
78 Tri-horn Shepherd
8 Tropico
109 Ultimate Force
13 Unicorn Fish
20 Urth, Purifying Elemental
75 Vampire Silphy
88 Virtual Tripwire
23 Wandering Braineater
40 Writhing Bone Ghoul
26 Zagaan, Knight of Darkness
""".trim().lines().map { it.substringAfter(' ') to it.substringBefore(' ').toInt() }.groupBy { it.first[0] }.map { (c, l) -> Group("$c", l) }
    }
}
