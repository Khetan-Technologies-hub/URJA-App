package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.BonusQuestionKind
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.PredictionBonusQuestion
import com.khetantechnologies.urja.model.SportCategory
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.khetantechnologies.urja.model.VenueInfo

/**
 * Pure Kotlin prediction rules & automatic grading engine (E4.2, E4.3).
 * Winner is worth the least, winning margin more, top performer the most,
 * and answering every question correctly earns an additional Perfect Sweep bonus.
 */
object DefaultPredictionGrader : PredictionGrader {

    override fun canPredict(match: FestMatch): Boolean = match.status == MatchStatus.UPCOMING

    override fun gradePrediction(
        match: FestMatch,
        prediction: UserPrediction,
        officialWinner: String,
        officialBonusAnswers: Map<String, String>,
    ): UserPrediction {
        var total = 0
        val breakdown = mutableListOf<String>()

        val winnerCorrect = prediction.pickedWinner == officialWinner
        if (winnerCorrect) {
            total += PointsConfig.WINNER_POINTS
            breakdown += "Winner ($officialWinner): +${PointsConfig.WINNER_POINTS} pts"
        } else {
            breakdown += "Winner missed (picked ${prediction.pickedWinner}, actual $officialWinner): +0 pts"
        }

        var bonusCorrectCount = 0
        for (question in match.bonusQuestions) {
            val userPick = prediction.bonusAnswers[question.id]
            val actual = officialBonusAnswers[question.id] ?: question.officialAnswer
            if (userPick != null && actual != null) {
                if (userPick == actual) {
                    total += question.pointsReward
                    bonusCorrectCount++
                    breakdown += "${question.prompt}: +${question.pointsReward} pts"
                } else {
                    breakdown += "${question.prompt} missed (actual: $actual): +0 pts"
                }
            }
        }

        val hasBonusQuestions = match.bonusQuestions.isNotEmpty()
        val perfectSweep = winnerCorrect && hasBonusQuestions && bonusCorrectCount == match.bonusQuestions.size
        if (perfectSweep) {
            total += PointsConfig.PERFECT_SWEEP_BONUS
            breakdown += "All-Correct Perfect Sweep Bonus: +${PointsConfig.PERFECT_SWEEP_BONUS} pts"
        }

        return prediction.copy(
            isGraded = true,
            pointsAwarded = total,
            perfectSweepEarned = perfectSweep,
            gradingBreakdown = breakdown,
        )
    }
}

/**
 * In-memory demo data source (E0.6) providing complete sample data for M0–M3
 * so every screen, live ticker, prediction settlement, venue check-in, and goodie redemption
 * works smoothly offline before M4 backend APIs are wired.
 */
open class DemoUrjaRepository :
    AuthRepository,
    CatalogRepository,
    MatchRepository,
    EngagementCatalogRepository,
    FestContentRepository,
    PointsRepository {

    private val registeredUsers = mutableMapOf(
        "demo@urja2027.edu" to (
            "urja2027" to UserProfile(
                id = "demo_athlete",
                name = "Arjun Gill",
                email = "demo@urja2027.edu",
                college = "TIET Patiala",
                rollNumber = "102403408",
                sportsOfInterest = listOf("Cricket", "Kabaddi", "Chess"),
                passCode = "URJA27-GILL",
            )
        ),
        "ananya@pec.edu.in" to (
            "pec2027" to UserProfile(
                id = "ananya_pec",
                name = "Ananya Sharma",
                email = "ananya@pec.edu.in",
                college = "PEC Chandigarh",
                rollNumber = "23104088",
                sportsOfInterest = listOf("Basketball", "Athletics"),
                passCode = "URJA27-ANNY",
            )
        ),
    )

    override val participatingColleges: List<String> = listOf(
        "TIET Patiala",
        "PEC Chandigarh",
        "NIT Jalandhar",
        "IIT Ropar",
        "BITS Pilani",
        "DTU Delhi",
        "NSUT Delhi",
        "LNMIIT Jaipur",
        "NIT Kurukshetra",
        "IIT Mandi",
    )

    override val sportsInterests: List<String> = listOf(
        "Cricket",
        "Kabaddi",
        "Archery",
        "Chess",
        "Wrestling",
        "Hockey",
        "Basketball",
        "Football",
        "Athletics",
        "Kho-Kho",
        "Badminton",
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun signInWithGoogle(): Result<UserProfile> {
        // Demo backend: any Google sign-in resolves to the seeded demo athlete.
        val profile = demoUser()
        cacheProfile(profile)
        return Result.success(profile)
    }

    override suspend fun signInWithApple(): Result<UserProfile> = signInWithGoogle()

    override suspend fun deleteAccount(): Result<Unit> =
        Result.failure(IllegalStateException(AccountDeletionStrings.UNAVAILABLE))

    override suspend fun demoUser(): UserProfile {
        val profile = registeredUsers["demo@urja2027.edu"]!!.second
        cacheProfile(profile)
        return profile
    }

    override suspend fun restoreSession(): UserProfile? {
        val cached = readCachedProfile()
            ?.let { runCatching { json.decodeFromString<UserProfile>(it) }.getOrNull() }
        return cached?.takeIf { it.id == "demo_athlete" }
    }

    override suspend fun signOut() {
        clearCachedProfile()
    }

    private fun cacheProfile(profile: UserProfile) {
        runCatching { writeCachedProfile(json.encodeToString(profile)) }
    }

    private val aadiSports: List<HeritageSport> = listOf(
        HeritageSport(
            id = "sport_wrestling_aadi",
            era = UrjaEra.AADI,
            name = "Wrestling",
            traditionalTitle = "Malla-Yuddha",
            period = "c. 3000 BCE · Vedic & Epic Age",
            originRegion = "Pan-Indian Gurukuls & Earthen Pits",
            summary = "Ancient Indian grappling codified in the Malla Purana — fusing breath discipline, balance, and pure strength.",
            historyStory = "From descriptions in the Mahabharata and Ramayana to the medieval Malla Purana, Malla-Yuddha trained warriors in four distinct grappling disciplines: Hanumanti (technical), Jambuvanti (locks), Jarasandhi (joint control), and Bhimaseni (sheer power).",
            howItIsPlayed = "Two grapplers compete bare-handed on prepared earth, seeking to pin the opponent's shoulders cleanly while relying on leverage, stance control, and endurance.",
            urjaFormatAndRules = listOf(
                "UWW Freestyle weight categories (57kg, 65kg, 74kg, 86kg, 97kg)",
                "Two 3-minute periods with a 30-second rest interval",
                "Victory by fall (pin), technical superiority (10-point lead), or points",
            ),
            iconKey = "wrestling",
            linkedSportName = "Wrestling",
        ),
        HeritageSport(
            id = "sport_archery_aadi",
            era = UrjaEra.AADI,
            name = "Archery",
            traditionalTitle = "Dhanurvidya",
            period = "c. 1500 BCE · Classical Antiquity",
            originRegion = "Subcontinent Gurukul Tradition",
            summary = "Revered as a science of stillness and focus — training eye, breath, and posture before the arrow leaves the string.",
            historyStory = "Dhanurvidya elevated archery into a meditative athletic craft. Legendary archers practiced shooting at moving reflections and sound-guided targets, forging India's timeless precision mindset.",
            howItIsPlayed = "Archers release arrows across fixed target distances aiming for the 10-point inner gold ring across timed ends.",
            urjaFormatAndRules = listOf(
                "30m Indian Round & 50m Recurve individual knockout brackets",
                "Ranking round of 36 arrows followed by head-to-head set system",
                "6 set points win the match; 1-arrow closest-to-center shoot-off on tie",
            ),
            iconKey = "archery",
            linkedSportName = "Archery",
        ),
        HeritageSport(
            id = "sport_kalari_aadi",
            era = UrjaEra.AADI,
            name = "Kalaripayattu",
            traditionalTitle = "Mother of Martial Arts",
            period = "c. 300 BCE · Sangam Era",
            originRegion = "Kerala & Southern Coast",
            summary = "One of the oldest living martial traditions on Earth, uniting explosive leaps, animal stances, and razor reflexes.",
            historyStory = "Born in the earthen kalari pits of Kerala, Kalaripayattu begins with Meipayattu — full-body conditioning sequences mimicking the lion, elephant, horse, wild boar, and serpent.",
            howItIsPlayed = "Practitioners execute choreographed agility sequences, sparring drills, and traditional shield-and-staff exchanges evaluated on balance, speed, and precision.",
            urjaFormatAndRules = listOf(
                "URJA Opening Gala Live Exhibition & Agility Challenge",
                "Evaluated on fluidity, stance control, explosive height & timing",
                "Open workshop session for visiting college athletes on Day 1",
            ),
            iconKey = "kalari",
            linkedSportName = "Kalaripayattu",
        ),
        HeritageSport(
            id = "sport_chaturanga_aadi",
            era = UrjaEra.AADI,
            name = "Chaturanga",
            traditionalTitle = "Birthplace of Chess",
            period = "c. 6th Century CE · Gupta Empire",
            originRegion = "Northern India",
            summary = "The 8x8 four-division strategy game that travelled the Silk Road and grew into modern global chess.",
            historyStory = "Named after the four wings of an ancient army — infantry (pawns), cavalry (knights), elephants (bishops), and chariots (rooks) — Chaturanga laid the rules of tactical mind sport that India dominates again today.",
            howItIsPlayed = "Two players command 16 pieces on an 8x8 board, maneuvering under clock pressure to checkmate the opponent's king.",
            urjaFormatAndRules = listOf(
                "9-Round Swiss Rapid (10+5) & 4-Board Inter-College Blitz Final (5+3)",
                "FIDE touch-move & illegal-move rules enforced on digital clocks",
                "Armageddon decider (5 min White vs 4 min Black) on Finals tie",
            ),
            iconKey = "chess",
            linkedSportName = "Chess",
        ),
    )

    private val virasatSports: List<HeritageSport> = listOf(
        HeritageSport(
            id = "sport_kabaddi",
            era = UrjaEra.VIRASAT,
            name = "Kabaddi",
            traditionalTitle = "Hu-Tu-Tu · Breath of Grit",
            period = "Centuries-Old Village & Akhada Staple",
            originRegion = "Punjab, Maharashtra, Tamil Nadu & Nationwide",
            summary = "Zero equipment, pure lung power — breathless raids, chain tackles, and split-second escapes.",
            historyStory = "Played under red soil and village floodlights for generations, Kabaddi honed peripheral vision and fearless teamwork across India before conquering the Asian Games and Pro Kabaddi arenas.",
            howItIsPlayed = "A single raider crosses into the opponent's half chanting 'Kabaddi' in one breath, tagging defenders and crossing back over the mid-line within 30 seconds while 7 defenders attempt to trap them.",
            urjaFormatAndRules = listOf(
                "7-a-side Standard Style on competition foam mats (two 20-min halves)",
                "30-second raid clock, Do-or-Die raid on the 3rd empty raid",
                "Super Tackle (+2 pts) when 3 or fewer defenders stop a raider; All-Out (+2 pts)",
            ),
            iconKey = "kabaddi",
            linkedSportName = "Kabaddi",
        ),
        HeritageSport(
            id = "sport_khokho",
            era = UrjaEra.VIRASAT,
            name = "Kho-Kho",
            traditionalTitle = "Chase of Lightning",
            period = "Traditional Deccan & Maratha Heritage",
            originRegion = "Maharashtra & Central India",
            summary = "Explosive tag-and-chase sprints testing razor turns, pole dives, and instant relay hand-offs.",
            historyStory = "Rooted in ancient chariot-chase drills and codified in Pune in the early 20th century, Kho-Kho became one of India's fastest school and university field sports.",
            howItIsPlayed = "Nine chasers sit in alternating directions along a central lane while three defenders dodge across the court; passing a sharp 'Kho!' hands the chase instantly to a seated teammate.",
            urjaFormatAndRules = listOf(
                "Two innings per team; each turn lasts 9 minutes with 3-minute breaks",
                "9 active players on court + 3 substitutes per inter-college squad",
                "Points awarded for every defender tagged; Sky-Dive & Pole-Dive legal",
            ),
            iconKey = "khokho",
            linkedSportName = "Kho-Kho",
        ),
        HeritageSport(
            id = "sport_mallakhamb",
            era = UrjaEra.VIRASAT,
            name = "Mallakhamb",
            traditionalTitle = "Wrestler's Pole",
            period = "12th Century — Revived 18th Century",
            originRegion = "Maharashtra & Madhya Pradesh",
            summary = "Gravity-defying aerial acrobatics on a vertical teak pole or hanging rope demanding supreme core control.",
            historyStory = "Revived by Balambhatta Dada Deodhar in the Peshwa era to train wrestlers in grip and agility, Mallakhamb evolved into an awe-inspiring standalone gymnastic discipline.",
            howItIsPlayed = "Athletes mount a tapered oiled wooden pole (or cotton rope) to link holds, inversions, spins, and dismounts within a 90-second routine.",
            urjaFormatAndRules = listOf(
                "URJA Heritage Showcase featuring Pole & Rope Mallakhamb masters",
                "Scored on difficulty, aerial balance, smooth transitions & clean dismount",
                "Live interactive core-strength challenge for campus spectators",
            ),
            iconKey = "mallakhamb",
            linkedSportName = "Mallakhamb",
        ),
        HeritageSport(
            id = "sport_kushti",
            era = UrjaEra.VIRASAT,
            name = "Kushti",
            traditionalTitle = "Pehlwani Akhada",
            period = "16th Century to Modern Era",
            originRegion = "Punjab, Haryana, UP & Kolhapur",
            summary = "Red-clay akhada wrestling forged through dawn vyayam, mud-pit discipline, and brotherhood.",
            historyStory = "Blending ancient Malla-Yuddha with Persian grappling traditions, Indian akhadas produced generations of Rustam-e-Hind champions and laid the foundation for India's modern Olympic wrestling medals.",
            howItIsPlayed = "Grapplers enter a soft clay-and-turmeric pit, using classic Indian moves like the Dhobi Pachad and Kalajang to bring the opponent's shoulders cleanly to the soil.",
            urjaFormatAndRules = listOf(
                "URJA Traditional Kushti Exhibition + Weight-Class Mat Tournament",
                "Clean shoulder-pin victory or technical point scoring",
                "Strict sportsmanship & referee safety oversight",
            ),
            iconKey = "wrestling",
            linkedSportName = "Wrestling",
        ),
        HeritageSport(
            id = "sport_hockey",
            era = UrjaEra.VIRASAT,
            name = "Field Hockey",
            traditionalTitle = "Hockey's Golden Era · 8 Olympic Golds",
            period = "1928 – 1980 · World Dominance",
            originRegion = "Punjab, Jhansi, Bhopal & All-India",
            summary = "Six consecutive Olympic golds from 1928 to 1956 — artistry, wristy dribbling, and poetic team passing.",
            historyStory = "Between Amsterdam 1928 and Melbourne 1956, India won 6 straight Olympic hockey golds, scoring 197 goals while conceding just 8! Led by Major Dhyan Chand and later Balbir Singh Sr., India turned hockey into global poetry, adding two more golds in 1964 and 1980 and sparking a modern revival with back-to-back Olympic bronze medals in Tokyo and Paris.",
            howItIsPlayed = "Two 11-player sides compete across four 15-minute quarters on turf using curved sticks to thread passes and strike inside the shooting circle (D).",
            urjaFormatAndRules = listOf(
                "11-a-side Inter-College Turf Classic (four 15-minute quarters)",
                "Penalty corners & 8-second one-on-one shootouts on knockout ties",
                "Dedicated Golden Era Tribute Guard of Honour before the Final",
            ),
            iconKey = "hockey",
            linkedSportName = "Hockey",
        ),
    )

    // At least 8 legends focused on traditional & foundational Indian sports (E2.2)
    private val legendsList: List<LegendProfile> = listOf(
        LegendProfile(
            id = "leg_dhyanchand",
            era = UrjaEra.AADI,
            name = "Major Dhyan Chand",
            sport = "Field Hockey",
            eraYears = "1928 – 1936",
            headline = "The Wizard of Hockey",
            story = "Widely revered as the greatest hockey player ever to hold a stick, Dhyan Chand led India to three consecutive Olympic gold medals (1928, 1932, 1936) with mesmerizing close control.",
            keyStats = listOf("3× Olympic Gold Medalist", "400+ International Goals", "National Sports Day honored on Aug 29"),
            quote = "When the ball touches the stick, it should listen like music.",
            imageDescription = "Heritage monogram emblem for Major Dhyan Chand in Field Hockey",
        ),
        LegendProfile(
            id = "leg_balbir",
            era = UrjaEra.AADI,
            name = "Balbir Singh Sr.",
            sport = "Field Hockey",
            eraYears = "1948 – 1956",
            headline = "King of Olympic Finals",
            story = "Born in Punjab, Balbir Singh Sr. anchored independent India's hat-trick of Olympic hockey golds and still holds the unbreakable record for most goals scored in an Olympic hockey final.",
            keyStats = listOf("3× Olympic Gold (1948, 1952, 1956)", "5 Goals in 1952 Olympic Final", "Padma Shri Awardee"),
            quote = "Playing for India's tricolor makes every pain disappear.",
            imageDescription = "Heritage monogram emblem for Balbir Singh Sr. in Field Hockey",
        ),
        LegendProfile(
            id = "leg_jadhav",
            era = UrjaEra.AADI,
            name = "K. D. Jadhav",
            sport = "Kushti / Wrestling",
            eraYears = "1952 Helsinki",
            headline = "Pocket Dynamo",
            story = "Trained in the red-soil akhadas of Satara, Khashaba Dadasaheb Jadhav stunned the world at Helsinki 1952 to win independent India's very first individual Olympic medal.",
            keyStats = listOf("1952 Olympic Bronze (Bantamweight)", "First Individual Indian Olympic Medalist", "Trained in traditional Kushti akhadas"),
            quote = "An akhada teaches you never to yield an inch of ground.",
            imageDescription = "Heritage monogram emblem for K. D. Jadhav in Wrestling",
        ),
        LegendProfile(
            id = "leg_milkha",
            era = UrjaEra.VIRASAT,
            name = "Milkha Singh",
            sport = "Athletics · 400m",
            eraYears = "1958 – 1962",
            headline = "The Flying Sikh",
            story = "From training barefoot on dirt tracks to shattering the 400m Olympic record in Rome 1960, Milkha Singh proved Indian sprinters belonged beside the fastest athletes on Earth.",
            keyStats = listOf("4× Asian Games Gold Medalist", "1958 Commonwealth Games Gold", "45.6s legendary Rome 1960 run"),
            quote = "Hard work, willpower, and dedication — there is no shortcut to the finish line.",
            imageDescription = "Heritage monogram emblem for Milkha Singh in Athletics",
        ),
        LegendProfile(
            id = "leg_ptusha",
            era = UrjaEra.VIRASAT,
            name = "P. T. Usha",
            sport = "Track & Field",
            eraYears = "1982 – 1990",
            headline = "Payyoli Express",
            story = "India's golden queen of track and field missed an Olympic medal by 1/100th of a second in 1984 and then dominated Asia with 4 gold medals at the 1986 Seoul Asian Games.",
            keyStats = listOf("4 Golds + 1 Silver at 1986 Asian Games", "100+ International Medals", "Trailblazer for Indian women in athletics"),
            quote = "Every stride on the track carried a generation of Indian women forward.",
            imageDescription = "Heritage monogram emblem for P. T. Usha in Track & Field",
        ),
        LegendProfile(
            id = "leg_anup",
            era = UrjaEra.VIRASAT,
            name = "Anup Kumar",
            sport = "Kabaddi",
            eraYears = "2010 – 2018",
            headline = "Captain Cool of Kabaddi",
            story = "Master of the toe-touch and calm under Do-or-Die pressure, Anup Kumar captained India to the 2016 Kabaddi World Cup title and turned Pro Kabaddi into household prime-time drama.",
            keyStats = listOf("2016 Kabaddi World Cup Captain", "2× Asian Games Gold (2010, 2014)", "Arjuna Awardee · PKL Champion"),
            quote = "Calm breathing beats panic on every single raid.",
            imageDescription = "Heritage monogram emblem for Anup Kumar in Kabaddi",
        ),
        LegendProfile(
            id = "leg_malleswari",
            era = UrjaEra.VIRASAT,
            name = "Karnam Malleswari",
            sport = "Weightlifting",
            eraYears = "1994 – 2000",
            headline = "Iron Lady of India",
            story = "At Sydney 2000, Karnam Malleswari lifted 240 kg to become the first Indian woman ever to stand on an Olympic podium — rewriting Indian sports history forever.",
            keyStats = listOf("2000 Sydney Olympic Bronze", "2× World Weightlifting Champion", "First Indian Woman Olympic Medalist"),
            quote = "Strength is built silently, lift after lift, long before the podium.",
            imageDescription = "Heritage monogram emblem for Karnam Malleswari in Weightlifting",
        ),
        LegendProfile(
            id = "leg_padukone",
            era = UrjaEra.VIRASAT,
            name = "Prakash Padukone",
            sport = "Badminton",
            eraYears = "1978 – 1983",
            headline = "Pioneer of World #1",
            story = "Conquering the All England Open in 1980 to become World No. 1, Prakash Padukone built the modern blueprint for Indian badminton academies and world champions.",
            keyStats = listOf("1980 All England Open Champion", "Former World No. 1", "1983 World Championships Bronze"),
            quote = "Deception and footwork make the court twice as big for your opponent.",
            imageDescription = "Heritage monogram emblem for Prakash Padukone in Badminton",
        ),
    )

    private val editionsList: List<PastEdition> = listOf(
        PastEdition(
            year = 2026,
            tagline = "Ignite The Spirit · Greek Mythology Edition",
            championCollege = "TIET Patiala",
            runnerUpCollege = "PEC Chandigarh",
            collegesCount = 42,
            athletesCount = 2450,
            highlights = listOf(
                "Golden-raid Kabaddi Final thriller before a packed 2,200-strong Akhada crowd",
                "18 inter-college sports across 3 floodlit days",
                "First women's cricket exhibition under stadium lights",
            ),
        ),
        PastEdition(
            year = 2025,
            tagline = "Ignite The Spirit · Rise of the Arena",
            championCollege = "PEC Chandigarh",
            runnerUpCollege = "DTU Delhi",
            collegesCount = 38,
            athletesCount = 2120,
            highlights = listOf(
                "Super-Over T20 Final settled on the very last delivery",
                "Record 340 entries in Athletics & Javelin Throw",
            ),
        ),
        PastEdition(
            year = 2024,
            tagline = "Pulse of Champions",
            championCollege = "DTU Delhi",
            runnerUpCollege = "TIET Patiala",
            collegesCount = 34,
            athletesCount = 1860,
            highlights = listOf(
                "9-year 4×400m inter-college relay record shattered",
                "Debut of Blitz Chess & Night 3×3 Basketball",
            ),
        ),
        PastEdition(
            year = 2023,
            tagline = "Back on the Turf",
            championCollege = "TIET Patiala",
            runnerUpCollege = "NIT Jalandhar",
            collegesCount = 29,
            athletesCount = 1540,
            highlights = listOf(
                "Triumphant full-capacity return of campus sporting rivalries",
                "Inaugural Heritage Kushti & Kho-Kho Showcase",
            ),
        ),
    )

    private val milestonesList: List<TransformationMilestone> = listOf(
        TransformationMilestone(
            id = "m_1983",
            year = "1983",
            title = "Prudential World Cup",
            detail = "Lord's balcony triumph ignited a billion dreams and turned Indian cricket into a cultural phenomenon.",
        ),
        TransformationMilestone(
            id = "m_2008",
            year = "2008",
            title = "Abhinav Bindra's Olympic Gold",
            detail = "10m Air Rifle gold in Beijing proved Indian individual athletes could stand atop the Olympic podium.",
        ),
        TransformationMilestone(
            id = "m_ipl",
            year = "2008+",
            title = "IPL Broadcast Era",
            detail = "Floodlit stadiums, global audiences, world-class fitness, and fearless young Indian match-winners.",
        ),
        TransformationMilestone(
            id = "m_pkl",
            year = "2014+",
            title = "Pro Kabaddi League",
            detail = "Transformed India's beloved traditional sport into a prime-time televised arena spectacle.",
        ),
    )

    private val futureChampionsList: List<FutureChampion> = listOf(
        FutureChampion(
            id = "fc_neeraj",
            name = "Neeraj Chopra",
            discipline = "Javelin Throw",
            badge = "OLYMPIC ICON",
            achievement = "Olympic Gold & Silver, World Champion — inspiring every campus track athlete to aim past 90m.",
        ),
        FutureChampion(
            id = "fc_gukesh",
            name = "D. Gukesh",
            discipline = "Chess",
            badge = "WORLD CHAMP",
            achievement = "Youngest World Chess Champion in history — bringing Chaturanga's crown home to India.",
        ),
        FutureChampion(
            id = "fc_olympiad",
            name = "Chess Olympiad Squad",
            discipline = "Open & Women Gold",
            badge = "DOUBLE GOLD",
            achievement = "Historic twin Olympiad gold medals proving India's unmatched depth across the 64 squares.",
        ),
        FutureChampion(
            id = "fc_asian",
            name = "Asian Games Contingent",
            discipline = "Multi-Sport Surge",
            badge = "100+ MEDALS",
            achievement = "Landmark medal haul across athletics, shooting, archery, kabaddi, squash & badminton.",
        ),
        FutureChampion(
            id = "fc_urja",
            name = "URJA 2027 Contenders",
            discipline = "Campus Athletes",
            badge = "NEXT GEN",
            achievement = "2,800+ student athletes from 45+ colleges competing right here across 4 eras of glory.",
        ),
    )

    private val venuesList: List<VenueInfo> = listOf(
        VenueInfo(
            id = "v_cricket",
            name = "Main Cricket Stadium",
            campusZone = "North Sports Complex",
            coordinatesLabel = "30.3564° N, 76.3647° E",
            sportsHosted = listOf("Cricket", "Opening Ceremony"),
            capacity = 4500,
            addressText = "Sample address · North Sports Complex, Thapar campus, Patiala",
            lat = 30.3564,
            lng = 76.3647,
        ),
        VenueInfo(
            id = "v_akhada",
            name = "Akhada & Mat Arena",
            campusZone = "Central Heritage Plaza",
            coordinatesLabel = "30.3548° N, 76.3659° E",
            sportsHosted = listOf("Kabaddi", "Kushti / Wrestling", "Mallakhamb"),
            capacity = 2200,
            addressText = "Sample address · Central Heritage Plaza, Thapar campus, Patiala",
            lat = 30.3548,
            lng = 76.3659,
        ),
        VenueInfo(
            id = "v_bball",
            name = "Floodlit Basketball Courts",
            campusZone = "West Arena Block",
            coordinatesLabel = "30.3539° N, 76.3632° E",
            sportsHosted = listOf("Basketball", "Badminton Annex"),
            capacity = 1400,
            addressText = "Sample address · West Arena Block, Thapar campus, Patiala",
            lat = 30.3539,
            lng = 76.3632,
        ),
        VenueInfo(
            id = "v_track",
            name = "Synthetic Athletics & Turf Oval",
            campusZone = "East Stadium Oval",
            coordinatesLabel = "30.3555° N, 76.3681° E",
            sportsHosted = listOf("Hockey", "Football", "Javelin & Track", "Kho-Kho"),
            capacity = 3200,
            addressText = "Sample address · East Stadium Oval, Thapar campus, Patiala",
            lat = 30.3555,
            lng = 76.3681,
        ),
        VenueInfo(
            id = "v_chess",
            name = "Grandmaster Hall",
            campusZone = "Main Auditorium Wing",
            coordinatesLabel = "30.3542° N, 76.3644° E",
            sportsHosted = listOf("Chess / Chaturanga"),
            capacity = 650,
            addressText = "Sample address · Main Auditorium Wing, Thapar campus, Patiala",
            lat = 30.3542,
            lng = 76.3644,
        ),
        VenueInfo(
            id = "v_archery",
            name = "Dhanurvidya Range Lawn",
            campusZone = "South Practice Fields",
            coordinatesLabel = "30.3512° N, 76.3668° E",
            sportsHosted = listOf("Archery"),
            capacity = 400,
            addressText = "Sample address · South Practice Fields, Thapar campus, Patiala",
            lat = 30.3512,
            lng = 76.3668,
        ),
    )

    private val eventsList: List<SportEvent> = listOf(
        SportEvent(
            id = "ev_kabaddi",
            name = "Virasat Floodlit Kabaddi",
            sport = "Kabaddi",
            category = SportCategory.TRADITIONAL,
            eraLink = UrjaEra.VIRASAT,
            rulesSummary = "7-a-side standard mat rules • 30s raid clock • Do-or-Die & Super Tackle active.",
            minTeamSize = 7,
            maxTeamSize = 12,
            scheduleLabel = "19–21 Feb · 05:30 PM",
            venueId = "v_akhada",
            venueName = "Akhada & Mat Arena",
            prizePool = "₹45,000 + Belts",
            slotsTaken = 11,
            maxSlots = 12,
        ),
        SportEvent(
            id = "ev_khokho",
            name = "Kho-Kho Sprint Cup",
            sport = "Kho-Kho",
            category = SportCategory.TRADITIONAL,
            eraLink = UrjaEra.VIRASAT,
            rulesSummary = "9 active players + 3 subs • Two 9-minute chase turns per innings.",
            minTeamSize = 9,
            maxTeamSize = 12,
            scheduleLabel = "20–21 Feb · 11:00 AM",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            prizePool = "₹32,000 + Trophy",
            slotsTaken = 9,
            maxSlots = 12,
        ),
        SportEvent(
            id = "ev_archery",
            name = "Dhanurvidya Archery Open",
            sport = "Archery",
            category = SportCategory.TRADITIONAL,
            eraLink = UrjaEra.AADI,
            rulesSummary = "30m Indian Round & 50m Recurve individual ranking + knockout bracket.",
            minTeamSize = 1,
            maxTeamSize = 1,
            scheduleLabel = "19 Feb · 10:30 AM",
            venueId = "v_archery",
            venueName = "Dhanurvidya Range Lawn",
            prizePool = "₹25,000 + Medals",
            slotsTaken = 26,
            maxSlots = 32,
        ),
        SportEvent(
            id = "ev_wrestling",
            name = "Malla-Yuddha Wrestling Bout",
            sport = "Wrestling",
            category = SportCategory.TRADITIONAL,
            eraLink = UrjaEra.AADI,
            rulesSummary = "Individual weight-class freestyle bouts • Two 3-minute periods.",
            minTeamSize = 1,
            maxTeamSize = 1,
            scheduleLabel = "20 Feb · 03:00 PM",
            venueId = "v_akhada",
            venueName = "Akhada & Mat Arena",
            prizePool = "₹30,000 + Gada",
            slotsTaken = 19,
            maxSlots = 24,
        ),
        SportEvent(
            id = "ev_hockey",
            name = "Golden Era Hockey Classic",
            sport = "Hockey",
            category = SportCategory.TRADITIONAL,
            eraLink = UrjaEra.VIRASAT,
            rulesSummary = "11-a-side turf classic • Four 15-minute quarters • Shootout on knockout tie.",
            minTeamSize = 11,
            maxTeamSize = 16,
            scheduleLabel = "19–21 Feb · 08:30 AM",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            prizePool = "₹50,000 + Cup",
            slotsTaken = 7,
            maxSlots = 8,
        ),
        SportEvent(
            id = "ev_cricket",
            name = "URJA T20 Premier Cup",
            sport = "Cricket",
            category = SportCategory.MODERN,
            eraLink = UrjaEra.UDAAN,
            rulesSummary = "White-ball T20 knockout • 6-over powerplay • Super Over on tie.",
            minTeamSize = 11,
            maxTeamSize = 15,
            scheduleLabel = "19–21 Feb · 09:00 AM",
            venueId = "v_cricket",
            venueName = "Main Cricket Stadium",
            prizePool = "₹60,000 + Trophy",
            slotsTaken = 14,
            maxSlots = 16,
        ),
        SportEvent(
            id = "ev_basketball",
            name = "Udaan Night Basketball",
            sport = "Basketball",
            category = SportCategory.MODERN,
            eraLink = UrjaEra.UDAAN,
            rulesSummary = "FIBA 4×10 minute quarters under LED floodlights • 24s shot clock.",
            minTeamSize = 5,
            maxTeamSize = 12,
            scheduleLabel = "19–21 Feb · 06:30 PM",
            venueId = "v_bball",
            venueName = "Floodlit Basketball Courts",
            prizePool = "₹40,000 + Trophy",
            slotsTaken = 15,
            maxSlots = 16,
        ),
        SportEvent(
            id = "ev_chess",
            name = "Chaturanga → Gukesh Blitz",
            sport = "Chess",
            category = SportCategory.MODERN,
            eraLink = UrjaEra.VIJAY,
            rulesSummary = "4-board inter-college squad or solo entry • 5+3 FIDE Blitz clocks.",
            minTeamSize = 1,
            maxTeamSize = 4,
            scheduleLabel = "20 Feb · 11:00 AM",
            venueId = "v_chess",
            venueName = "Grandmaster Hall",
            prizePool = "₹30,000 + Boards",
            slotsTaken = 54,
            maxSlots = 64,
        ),
        SportEvent(
            id = "ev_athletics",
            name = "Vijay Track & Javelin Meet",
            sport = "Athletics",
            category = SportCategory.MODERN,
            eraLink = UrjaEra.VIJAY,
            rulesSummary = "100m, 400m, 4×400m Relay & Javelin Throw on synthetic 8-lane track.",
            minTeamSize = 1,
            maxTeamSize = 4,
            scheduleLabel = "20–21 Feb · 08:00 AM",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            prizePool = "₹50,000 + Spikes",
            slotsTaken = 68,
            maxSlots = 80,
        ),
    )

    override suspend fun getInitialMatches(): List<FestMatch> = listOf(
        FestMatch(
            id = "m_cric_live",
            sport = "Cricket",
            stage = "Quarter-Final 1",
            dayNumber = 1,
            dayLabel = "Day 1 · 19 Feb",
            startTimeLabel = "03:30 PM IST",
            countdownLabel = "LIVE NOW",
            clockOrDetail = "16.4 Ov • PEC need 27 off 20 balls",
            venueId = "v_cricket",
            venueName = "Main Cricket Stadium",
            teamA = "TIET Patiala",
            teamAShort = "TIET",
            teamB = "PEC Chandigarh",
            teamBShort = "PEC",
            scoreA = "164/4",
            scoreB = "138/6",
            status = MatchStatus.LIVE,
            isStreamed = true,
            streamChannel = "URJA TV 1 · Stadium Cam HD",
            streamViewers = 1842,
            lockedAtLabel = "Locked at 03:30 PM",
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_cric_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1–15 runs", "16–30 runs", "Wickets / Last-over"),
                ),
                PredictionBonusQuestion(
                    id = "q_cric_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "Top Performer / MVP",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Kabir Sharma (TIET)", "Rohan Verma (PEC)", "Arjun Gill (TIET)"),
                ),
            ),
        ),
        FestMatch(
            id = "m_kab_live",
            sport = "Kabaddi",
            stage = "Semi-Final 1",
            dayNumber = 1,
            dayLabel = "Day 1 · 19 Feb",
            startTimeLabel = "05:30 PM IST",
            countdownLabel = "LIVE NOW",
            clockOrDetail = "2nd Half 34:12 • Do-or-Die Raid!",
            venueId = "v_akhada",
            venueName = "Akhada & Mat Arena",
            teamA = "NIT Jalandhar",
            teamAShort = "NITJ",
            teamB = "DTU Delhi",
            teamBShort = "DTU",
            scoreA = "31",
            scoreB = "29",
            status = MatchStatus.LIVE,
            isStreamed = true,
            streamChannel = "URJA TV 2 · Akhada Mat Cam HD",
            streamViewers = 1295,
            lockedAtLabel = "Locked at 05:30 PM",
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_kab_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1–3 pts (Thriller)", "4–8 pts", "9+ pts"),
                ),
                PredictionBonusQuestion(
                    id = "q_kab_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "Best Raider",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Vikrant Hooda (NITJ)", "Aman Malik (DTU)", "Harshdeep (NITJ)"),
                ),
            ),
        ),
        FestMatch(
            id = "m_bball_up",
            sport = "Basketball",
            stage = "Semi-Final 2",
            dayNumber = 2,
            dayLabel = "Day 2 · 20 Feb",
            startTimeLabel = "06:30 PM IST",
            countdownLabel = "Starts in 2h 15m",
            clockOrDetail = "Predictions OPEN • Locks at 06:30 PM",
            venueId = "v_bball",
            venueName = "Floodlit Basketball Courts",
            teamA = "TIET Patiala",
            teamAShort = "TIET",
            teamB = "IIT Ropar",
            teamBShort = "IITR",
            scoreA = "—",
            scoreB = "—",
            status = MatchStatus.UPCOMING,
            isStreamed = true,
            streamChannel = "URJA TV 3 · Floodlit Court",
            streamViewers = 0,
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_bb_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1–5 pts", "6–14 pts", "15+ pts"),
                ),
                PredictionBonusQuestion(
                    id = "q_bb_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "Top Scorer",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Devansh Mehta (TIET)", "Siddharth Rao (IITR)", "Pranav Sood (TIET)"),
                ),
            ),
        ),
        FestMatch(
            id = "m_foot_up",
            sport = "Football",
            stage = "Quarter-Final 2",
            dayNumber = 2,
            dayLabel = "Day 2 · 20 Feb",
            startTimeLabel = "04:00 PM IST",
            countdownLabel = "Starts in 18h",
            clockOrDetail = "Predictions OPEN • Inter-college rivalry",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            teamA = "BITS Pilani",
            teamAShort = "BITS",
            teamB = "NSUT Delhi",
            teamBShort = "NSUT",
            scoreA = "—",
            scoreB = "—",
            status = MatchStatus.UPCOMING,
            isStreamed = true,
            streamChannel = "URJA TV 1 · Stadium Pitch Cam",
            streamViewers = 0,
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_ft_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1 Goal / Penalties", "2 Goals", "3+ Goals"),
                ),
                PredictionBonusQuestion(
                    id = "q_ft_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "First Goalscorer",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Raghav Nair (BITS)", "Karan Kapoor (NSUT)", "Penalty / Set Piece"),
                ),
            ),
        ),
        FestMatch(
            id = "m_chess_up",
            sport = "Chess",
            stage = "Grand Blitz Final",
            dayNumber = 3,
            dayLabel = "Day 3 · 21 Feb",
            startTimeLabel = "02:00 PM IST",
            countdownLabel = "Day 3 Feature",
            clockOrDetail = "Predictions OPEN • 4-Board 5+3 Clash",
            venueId = "v_chess",
            venueName = "Grandmaster Hall",
            teamA = "LNMIIT Jaipur",
            teamAShort = "LNMIIT",
            teamB = "PEC Chandigarh",
            teamBShort = "PEC",
            scoreA = "—",
            scoreB = "—",
            status = MatchStatus.UPCOMING,
            isStreamed = true,
            streamChannel = "URJA Chess Live · Board Feed",
            streamViewers = 0,
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_ch_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Final Board Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("2.5 – 1.5", "3.0 – 1.0", "Armageddon Tiebreak"),
                ),
                PredictionBonusQuestion(
                    id = "q_ch_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "Board 1 Winner",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Atharv Joshi (LNMIIT)", "Vivaan Sethi (PEC)", "Draw on Board 1"),
                ),
            ),
        ),
        FestMatch(
            id = "m_khokho_up",
            sport = "Kho-Kho",
            stage = "Semi-Final 1",
            dayNumber = 2,
            dayLabel = "Day 2 · 20 Feb",
            startTimeLabel = "11:00 AM IST",
            countdownLabel = "Tomorrow · 11 AM",
            clockOrDetail = "Predictions OPEN • Rapid 2-Innings",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            teamA = "TIET Patiala",
            teamAShort = "TIET",
            teamB = "NIT Kurukshetra",
            teamBShort = "NITK",
            scoreA = "—",
            scoreB = "—",
            status = MatchStatus.UPCOMING,
            isStreamed = false,
            streamChannel = "Highlights After Match",
            streamViewers = 0,
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_kk_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1–3 pts", "4–7 pts", "Innings Victory"),
                ),
            ),
        ),
        FestMatch(
            id = "m_hockey_done",
            sport = "Hockey",
            stage = "Group A Result",
            dayNumber = 1,
            dayLabel = "Day 1 · 19 Feb",
            startTimeLabel = "10:00 AM IST",
            countdownLabel = "COMPLETED",
            clockOrDetail = "TIET won 4–2 • Jaskaran Sandhu hat-trick (12', 38', 54')",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            teamA = "TIET Patiala",
            teamAShort = "TIET",
            teamB = "NIT Kurukshetra",
            teamBShort = "NITK",
            scoreA = "4",
            scoreB = "2",
            status = MatchStatus.COMPLETED,
            isStreamed = true,
            streamChannel = "Full Match Replay",
            streamViewers = 0,
            lockedAtLabel = "Locked at 10:00 AM",
            officialWinner = "TIET Patiala",
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_hk_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1 Goal", "2 Goals", "3+ Goals"),
                    officialAnswer = "2 Goals",
                ),
                PredictionBonusQuestion(
                    id = "q_hk_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "Player of the Match",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Jaskaran Sandhu (TIET)", "Gurpreet Gill (TIET)", "Sahil Deswal (NITK)"),
                    officialAnswer = "Jaskaran Sandhu (TIET)",
                ),
            ),
        ),
        FestMatch(
            id = "m_foot_done",
            sport = "Football",
            stage = "Quarter-Final 1",
            dayNumber = 1,
            dayLabel = "Day 1 · 19 Feb",
            startTimeLabel = "01:00 PM IST",
            countdownLabel = "COMPLETED",
            clockOrDetail = "TIET won 2–1 • Ravi Brar brace (31', 67')",
            venueId = "v_track",
            venueName = "Synthetic Athletics & Turf Oval",
            teamA = "TIET Patiala",
            teamAShort = "TIET",
            teamB = "LNMIIT Jaipur",
            teamBShort = "LNMIIT",
            scoreA = "2",
            scoreB = "1",
            status = MatchStatus.COMPLETED,
            isStreamed = true,
            streamChannel = "Full Match Replay",
            streamViewers = 0,
            lockedAtLabel = "Locked at 01:00 PM",
            officialWinner = "TIET Patiala",
            bonusQuestions = listOf(
                PredictionBonusQuestion(
                    id = "q_fd_margin",
                    kind = BonusQuestionKind.WINNING_MARGIN,
                    prompt = "Winning Margin",
                    pointsReward = PointsConfig.MARGIN_POINTS,
                    options = listOf("1 Goal / Penalties", "2 Goals", "3+ Goals"),
                    officialAnswer = "1 Goal / Penalties",
                ),
                PredictionBonusQuestion(
                    id = "q_fd_top",
                    kind = BonusQuestionKind.TOP_PERFORMER,
                    prompt = "First Goalscorer",
                    pointsReward = PointsConfig.TOP_PERFORMER_POINTS,
                    options = listOf("Ravi Brar (TIET)", "Raghav Nair (LNMIIT)", "Penalty / Set Piece"),
                    officialAnswer = "Ravi Brar (TIET)",
                ),
            ),
        ),
    )

    override fun simulateLiveScoreTick(match: FestMatch, tickCount: Int): FestMatch {
        if (match.status != MatchStatus.LIVE) return match
        return when (match.id) {
            "m_cric_live" -> {
                val runsB = 138 + (tickCount % 5) * 4
                val ballsLeft = (20 - (tickCount % 5) * 2).coerceAtLeast(6)
                val need = (165 - runsB).coerceAtLeast(2)
                match.copy(
                    scoreB = "$runsB/6",
                    clockOrDetail = "17.${tickCount % 6} Ov • PEC need $need off $ballsLeft balls",
                    streamViewers = 1842 + (tickCount % 7) * 19,
                )
            }
            "m_kab_live" -> {
                val a = 31 + (tickCount % 4)
                val b = 29 + ((tickCount + 1) % 3)
                match.copy(
                    scoreA = "$a",
                    scoreB = "$b",
                    clockOrDetail = "2nd Half 35:${10 + (tickCount % 45)} • Super Tackle ON!",
                    streamViewers = 1295 + (tickCount % 5) * 23,
                )
            }
            else -> match
        }
    }

    override suspend fun getGoodies(): List<GoodieItem> = listOf(
        GoodieItem(
            id = "g_cafe",
            name = "Arena Energy Fuel Combo",
            description = "Iced cold coffee + athlete protein wrap at Fest Food Court.",
            pointsCost = 180,
            stock = 42,
            tag = "INSTANT",
            pickupDesk = "Food Court Desk #2",
        ),
        GoodieItem(
            id = "g_pins",
            name = "Four Eras Enamel Pin Pack",
            description = "Collector set: AADI • VIRASAT • UDAAN • VIJAY metallic pins.",
            pointsCost = 250,
            stock = 28,
            tag = "COLLECTIBLE",
            pickupDesk = "URJA Merch Booth · Main Plaza",
        ),
        GoodieItem(
            id = "g_sipper",
            name = "URJA '27 Pro Athlete Sipper",
            description = "750ml matte obsidian insulated steel bottle with golden crest.",
            pointsCost = 350,
            stock = 20,
            tag = "POPULAR",
            pickupDesk = "URJA Merch Booth · Main Plaza",
        ),
        GoodieItem(
            id = "g_vip",
            name = "VIP Finals Courtside Pass",
            description = "Front-row seating + closing ceremony golden zone access.",
            pointsCost = 500,
            stock = 10,
            tag = "LIMITED",
            pickupDesk = "Main Stadium VIP Gate",
        ),
        GoodieItem(
            id = "g_jersey",
            name = "Official URJA 2027 Jersey",
            description = "Dry-fit athlete edition jersey with custom squad number.",
            pointsCost = 800,
            stock = 12,
            tag = "FLAGSHIP",
            pickupDesk = "URJA Merch Booth · Main Plaza",
        ),
        GoodieItem(
            id = "g_hoodie",
            name = "Champion Varsity Hoodie",
            description = "Heavyweight obsidian & saffron-gold embroidered varsity hoodie.",
            pointsCost = 1200,
            stock = 5,
            tag = "ELITE",
            pickupDesk = "URJA Merch Booth · Main Plaza",
        ),
    )

    override suspend fun getSeedLeaderboard(): List<LeaderboardEntry> = listOf(
        LeaderboardEntry("u_1", "Ananya Sharma", "PEC Chandigarh", 1250, 86),
        LeaderboardEntry("u_2", "Rohan Deshmukh", "TIET Patiala", 1120, 81),
        LeaderboardEntry("u_3", "Mehakpreet Kaur", "NIT Jalandhar", 980, 77),
        LeaderboardEntry("u_4", "Aarav Kulkarni", "BITS Pilani", 860, 73),
        LeaderboardEntry("u_5", "Ishita Bansal", "DTU Delhi", 740, 69),
        LeaderboardEntry("u_6", "Kunal Thakur", "IIT Ropar", 620, 64),
        LeaderboardEntry("u_7", "Sanya Verma", "LNMIIT Jaipur", 510, 61),
    )

    override suspend fun getAadiOriginSports(): List<HeritageSport> = aadiSports
    override suspend fun getVirasatTraditionalSports(): List<HeritageSport> = virasatSports
    override suspend fun getSportById(id: String): HeritageSport? =
        (aadiSports + virasatSports).firstOrNull { it.id == id }
    override suspend fun getLegends(): List<LegendProfile> = legendsList
    override suspend fun getLegendById(id: String): LegendProfile? = legendsList.firstOrNull { it.id == id }
    override suspend fun getPastEditions(): List<PastEdition> = editionsList
    override suspend fun getUdaanMilestones(): List<TransformationMilestone> = milestonesList
    override suspend fun getVijayFutureChampions(): List<FutureChampion> = futureChampionsList
    override suspend fun getEvents(): List<SportEvent> = eventsList
    override suspend fun getVenues(): List<VenueInfo> = venuesList
    override suspend fun getVenueById(id: String): VenueInfo? = venuesList.firstOrNull { it.id == id }
}
