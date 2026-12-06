package com.example.techtech

data class WordCard(
    val word: String,
    val transcription: String,
    val meaning: String,
    val level: String, // formal / neutral / informal / slang
    val example1: String,
    val example2: String,
    val antiExample: String,
    val antiNote: String,
    val topic: String = "",
    val status: String = "new", // new / learned / repeat
    val id: Long = 0,
    val timesSeen: Int = 0
)

data class Deck(val id: Long, val topic: String, val total: Int, val learned: Int)

data class SentenceAttempt(val id: Long, val text: String, val problems: Int, val createdAt: Long)

// built in decks for the quick topics
object BuiltInDecks {

    val devops = listOf(
        WordCard(
            "deploy", "/dɪˈplɔɪ/", "to release code so it runs on a server", "neutral",
            "We'll deploy the fix after lunch.",
            "Did you deploy to staging or straight to prod?",
            "I deployed my lunch in the microwave.",
            "Only used for software releases (or the army). For normal things it sounds weird unless you're joking."
        ),
        WordCard(
            "rollback", "/ˈrəʊlbæk/", "going back to the previous working version", "neutral",
            "The release broke login, so we did a rollback.",
            "Can we roll back to yesterday's version?",
            "The shop did a rollback of my money.",
            "It's about versions and changes. When a shop gives your money back it's a refund."
        ),
        WordCard(
            "hotfix", "/ˈhɒtfɪks/", "an urgent small fix pushed straight to production", "neutral",
            "We pushed a hotfix for the payment bug at 2am.",
            "Is this a hotfix or can it wait for the next sprint?",
            "I'll hotfix the typo in the README next month.",
            "Hotfix means urgent. A fix that waits a month isn't hot."
        ),
        WordCard(
            "flaky", "/ˈfleɪki/", "a test that passes or fails randomly", "informal",
            "That test is flaky, just re-run the pipeline.",
            "We need to sort out the flaky tests before the release.",
            "Incident report: the production database was a bit flaky.",
            "Too casual for an official report. Say 'unstable' or 'failing intermittently'."
        ),
        WordCard(
            "on call", "/ɒn ˈkɔːl/", "being the person who must react if something breaks", "neutral",
            "I'm on call this weekend, so I can't go hiking.",
            "Who's on call if the site goes down tonight?",
            "Sorry, can't talk, I'm on call with my mom.",
            "'On a call' = talking on the phone. 'On call' = ready to fix incidents."
        ),
        WordCard(
            "LGTM", "/ˌel dʒiː tiː ˈem/", "'looks good to me', used in code review", "slang",
            "LGTM, just fix the typo on line 40.",
            "Got two LGTMs, merging now.",
            "Dear Mr. Byrne, LGTM regarding the contract.",
            "Code review shorthand. Don't use it in formal emails or outside tech."
        )
    )

    val dublin = listOf(
        WordCard(
            "grand", "/ɡrænd/", "fine, okay, no problem", "informal",
            "How's the new job? Ah, it's grand.",
            "Don't worry about the spilled pint, you're grand.",
            "(to the bride) Your wedding was grand!",
            "In Ireland 'grand' usually means 'just ok', so it sounds like you weren't impressed."
        ),
        WordCard(
            "craic", "/kræk/", "fun, banter, news", "slang",
            "The craic was ninety last night!",
            "What's the craic? Haven't seen you in ages.",
            "Where can we get some craic after work?",
            "Sounds exactly like 'crack' (the drug). Don't put it after 'get' or 'buy'."
        ),
        WordCard(
            "deadly", "/ˈdɛdli/", "great, brilliant", "slang",
            "You got tickets? Deadly!",
            "That chipper is deadly, best chips in town.",
            "(at the doctor's) So the results are deadly?",
            "Outside casual chat 'deadly' means it can kill you. Avoid it in serious situations."
        ),
        WordCard(
            "eejit", "/ˈiːdʒɪt/", "idiot (usually not too harsh)", "slang",
            "Ah you eejit, you left your keys in the door again.",
            "Some eejit parked across my driveway.",
            "(to your new manager) Thanks for the feedback, you eejit.",
            "Friendly between mates, rude to people you don't know well."
        ),
        WordCard(
            "giving out", "/ˌɡɪvɪŋ ˈaʊt/", "complaining or scolding someone", "informal",
            "My mam was giving out to me for coming home late.",
            "He's always giving out about the buses.",
            "The company is giving out about free laptops for students.",
            "'Giving out about' means complaining, so this sounds like the company is annoyed about laptops."
        ),
        WordCard(
            "scarlet", "/ˈskɑːrlət/", "really embarrassed", "informal",
            "I was scarlet when I called the teacher 'Mam'.",
            "She was scarlet for him when he fell off the stage.",
            "I'm scarlet, I just won the lottery!",
            "It's about embarrassment, not about being happy or excited."
        )
    )

    val gaming = listOf(
        WordCard(
            "GG", "/ˌdʒiː ˈdʒiː/", "'good game', said at the end of a match", "slang",
            "GG everyone, close match!",
            "We lost, but GG, they played well.",
            "(2 minutes into the match after one bad fight) gg",
            "Typing it early means 'we already lost' and comes across as toxic."
        ),
        WordCard(
            "nerf", "/nɜːf/", "to make something weaker in an update", "slang",
            "They nerfed the sniper in the last patch.",
            "That character is way too strong, she needs a nerf.",
            "(to HR) Why did you nerf my salary?",
            "Okay as a joke with gamers, but in a real conversation say 'cut' or 'reduce'."
        ),
        WordCard(
            "grind", "/ɡraɪnd/", "repeating boring tasks to level up", "informal",
            "I grinded for three hours to get the rare sword.",
            "The early levels are a bit of a grind.",
            "I grinded the coffee beans this morning.",
            "For coffee the past tense is 'ground'. 'Grinded' is only the gaming slang."
        ),
        WordCard(
            "clutch", "/klʌtʃ/", "winning a tense moment when everything depends on you", "slang",
            "Last one alive against three, and he clutched it!",
            "That was a clutch shot in the final second.",
            "Let's clutch the meeting at 3pm.",
            "It means succeeding under pressure, not scheduling or grabbing something."
        ),
        WordCard(
            "noob", "/nuːb/", "a beginner (can be an insult)", "slang",
            "I'm a total noob at strategy games, go easy on me.",
            "Don't worry, everyone's a noob at first.",
            "(to a new teammate who just made a mistake) Uninstall, noob.",
            "Calling yourself a noob is fine. Calling others one is usually rude."
        ),
        WordCard(
            "tilted", "/ˈtɪltɪd/", "frustrated and playing worse because of it", "slang",
            "After three losses in a row I'm tilted, done for today.",
            "Don't get tilted, it's just one round.",
            "(to a doctor) I feel a bit tilted when I stand up.",
            "Only about frustration in games. If your head is spinning say 'dizzy'."
        )
    )

    // null if there is no deck for this topic
    fun find(topic: String): List<WordCard>? {
        val t = topic.lowercase()
        // devops first, "programming" contains "gam"
        if (t.contains("devops") || t.contains("program") || t.contains("code")) return devops
        if (t.contains("dublin") || t.contains("irish") || t.contains("pub")) return dublin
        if (t.contains("gam")) return gaming
        return null
    }
}
