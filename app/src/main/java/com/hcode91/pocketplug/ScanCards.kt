package com.hcode91.pocketplug

/** The cards of the consoles that read them: what each is called, and the number the core knows it by (option 1). */
internal object ScanCards {
    class Group(val name: String, val cards: List<Pair<String, Int>>)

    fun forMachine(id: String): List<Group> = when (id) {
        "duelmast" -> DUEL
        "dressmtv" -> DRESS
        "epo_es2j" -> SOCCER
        "epo_kabj" -> KITCHEN
        else -> emptyList()
    }

    private val DRESS by lazy {
        listOf(
            Group("Dress cards", ((2..24) + (26..28)).mapIndexed { i, n -> "Dress ${i + 1}" to n }),
            Group("Arrange cards (hair, jewels...)", ((29..34) + (36..40)).mapIndexed { i, n -> "Arrange ${i + 1}" to n }),
            Group("Outing cards", listOf("Rose garden" to 41, "Terrace" to 42, "Castle steps" to 43)),
        )
    }

    /** three cards for each of the national team's thirty players: a star and two of the three colours, four numbers apart */
    private val SOCCER by lazy {
        """
        Yoshikatsu Kawaguchi|s-gr
        Tsuneyasu Miyamoto|s-gr
        Yuji Nakazawa|sb-r
        Makoto Tanaka|s-gr
        Alessandro Santos|sbg-
        Shunsuke Nakamura|s-gr
        Hidetoshi Nakata|s-gr
        Shinji Ono|s-gr
        Takashi Fukunishi|sbg-
        Takayuki Suzuki|sb-r
        Naohiro Takahara|sb-r
        Seigo Narazaki|sb-r
        Yoichi Doi|sbg-
        Takayuki Chano|s-gr
        Atsuhiro Miura|sb-r
        Keisuke Tsuboi|s-gr
        Akira Kaji|sbg-
        Teruyuki Moniwa|sb-r
        Yasuhito Endo|sbg-
        Koji Nakata|sb-r
        Mitsuo Ogasawara|s-gr
        Junichi Inamoto|s-gr
        Yuki Abe|sbg-
        Masashi Motoyama|sbg-
        Atsushi Yanagisawa|sbg-
        Masashi Oguro|sbg-
        Yuichi Komano|sb-r
        Shinji Murai|sb-r
        Keiji Tamada|sbg-
        Yasuyuki Konno|sb-r
        """.trimIndent().lines().filter { it.isNotBlank() }.mapIndexed { i, l ->
            val (name, have) = l.split('|')
            Group(name, have.mapIndexedNotNull { k, c -> if (c == '-') null else listOf("Star card (special)", "Blue card", "Green card", "Red card")[k] to i * 4 + k + 1 })
        }
    }

    /** the picture cards that go through the reader, by what is on them */
    private val KITCHEN by lazy {
        """
        Fruit and vegetables=Apple:83,Aubergine:54,Avocado:3,Banana:93,Carrot:55,Celery:38,Chestnut:24,Cucumber:19,Grapes:92,Green pepper:101,Lettuce:87,Mandarin:73,Melon:75,Onion:41,Peach:76,Potato:102,Shiitake mushroom:34,Spinach:67,Spring onion:57,Strawberry:5,Sweetcorn:53,Tomato:51
        Food=Bean bun:2,Biscuit:109,Bread:100,Cake:27,Cheese:44,Chewing gum:95,Chocolate:45,Croquette:29,Curry and rice:110,Egg:42,Fish:31,Hamburger steak:61,Ham:60,Ice cream:1,Jam:103,Ketchup:25,Mayonnaise:70,Milk:105,Omelette rice:14,Pancakes:69,Pepper pot:107,Prawn:9,Pudding:98,Ramen:81,Sausage:39,Stew:33,Sweets:21,Yoghurt:80
        Flowers=Camellia:47,Carnation:17,Cherry blossom:32,Chrysanthemum:22,Cosmos:30,Dandelion:43,Hibiscus:59,Lily:79,Morning glory:4,Orchid:82,Pansy:97,Rose:94,Sunflower:63,Tulip:46,Violet:35
        Things=Book:68,Candle:88,Chair:6,Cup:28,Desk:48,Fork:64,Hairband:66,Kettle:77,Kitty:20,Magnifying glass:74,Microphone:71,Mimmy:72,Mirror:18,Mobile phone:26,Notebook:58,Organ:15,Paints:10,Pencil:11,Piano:99,Ribbon:84,Ring toss:89,Ring:78,Ruby:86,Rucksack:85,Shoes:23,Soap:37,Spoon:36,Swimming ring:7,Teddy bear:56,Television:50,Tissues:49,Toothbrush:62,Triangle:52,Umbrella:16,Vacuum cleaner:40,Violin:65,Washing hands:90,Watering can:106,Wristwatch:8,Xylophone:91
        """.trimIndent().lines().filter { it.isNotBlank() }.map { l ->
            Group(l.substringBefore('='), l.substringAfter('=').split(',').map { it.substringBefore(':') to it.substringAfter(':').toInt() })
        }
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
