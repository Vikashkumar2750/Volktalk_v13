package com.example.data.learn

/**
 * Curated, verified, ZERO-AI starter educational library (Batch 0 seed).
 * Every vocabulary word contains 3 natural Indian-context examples, Hindi meaning, and a practice MCQ.
 * Every Sanatan Wisdom lesson uses only authentic, well-known scripture references and separates
 * original text, Hindi meaning, English explanation, and modern application.
 *
 * Full targets (2,000 words / 150 grammar / 365 intellectual / 365 Sanatan / 13,000 Qs)
 * are imported over time via the Admin CMS bulk CSV/JSON uploader.
 */
object LearnStarterLibrary {

    val vocabWords: List<LearnVocabWord> = listOf(
        // --- BEGINNER (7) ---
        LearnVocabWord(
            id = "v_appreciate",
            word = "Appreciate",
            pronunciation = "uh-PREE-shee-ayt",
            englishMeaning = "To recognize the value or effort of someone or something with gratitude.",
            hindiMeaning = "सराहना करना / कद्र करना",
            partOfSpeech = "verb",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "I truly appreciate your help in preparing the office presentation on time.",
                "Parents appreciate when children speak politely to elders at home.",
                "Thank you for coming early; we appreciate your dedication."
            ),
            synonyms = listOf("value", "admire", "respect"),
            antonyms = listOf("ignore", "undervalue"),
            commonMistake = "Say 'I appreciate your help', not 'I am appreciate your help'.",
            practiceQuestion = "Which word means to value someone's effort?",
            practiceOptions = listOf("Appreciate", "Hesitate", "Avoid", "Cancel"),
            correctOptionIndex = 0,
            practiceExplanation = "Appreciate means to recognize someone's effort or value gratefully."
        ),
        LearnVocabWord(
            id = "v_reliable",
            word = "Reliable",
            pronunciation = "ri-LY-uh-buhl",
            englishMeaning = "Consistently good in quality or performance; able to be trusted.",
            hindiMeaning = "भरोसेमंद / विश्वसनीय",
            partOfSpeech = "adjective",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "This metro line is the most reliable way to reach the office during monsoon.",
                "Our local grocery shop is reliable for fresh milk every morning.",
                "A reliable teammate finishes tasks before the deadline."
            ),
            synonyms = listOf("trustworthy", "dependable"),
            antonyms = listOf("unreliable", "inconsistent"),
            commonMistake = "Do not confuse 'reliable' (trustworthy) with 'realizable' (achievable).",
            practiceQuestion = "Choose the synonym of 'Reliable':",
            practiceOptions = listOf("Careless", "Dependable", "Temporary", "Angry"),
            correctOptionIndex = 1,
            practiceExplanation = "Dependable means someone or something you can trust consistently."
        ),
        LearnVocabWord(
            id = "v_curious",
            word = "Curious",
            pronunciation = "KYOO-ree-uhs",
            englishMeaning = "Eager to know or learn something new.",
            hindiMeaning = "जिज्ञासु / जानने को उत्सुक",
            partOfSpeech = "adjective",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "The curious student asked three smart questions after the science class.",
                "I am curious to learn how UPI handles millions of payments daily.",
                "Children are naturally curious about how trains run on tracks."
            ),
            synonyms = listOf("inquisitive", "eager"),
            antonyms = listOf("uninterested", "indifferent"),
            commonMistake = "Use 'curious about' or 'curious to know', not 'curious for'.",
            practiceQuestion = "Fill in the blank: He is ___ to learn about Indian history.",
            practiceOptions = listOf("curious", "heavy", "noisy", "empty"),
            correctOptionIndex = 0,
            practiceExplanation = "'Curious to learn' means eager to find out more."
        ),
        LearnVocabWord(
            id = "v_manage",
            word = "Manage",
            pronunciation = "MAN-ij",
            englishMeaning = "To handle, control, or succeed in doing something.",
            hindiMeaning = "संभालना / प्रबंधन करना",
            partOfSpeech = "verb",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "She manages both her job and evening college classes very well.",
                "Please manage your monthly budget before Diwali shopping.",
                "Even during heavy traffic, we managed to reach the station on time."
            ),
            synonyms = listOf("handle", "organize", "cope"),
            antonyms = listOf("neglect", "mismanage"),
            commonMistake = "After 'manage', use 'to + verb' (managed to reach), not 'managed reaching'.",
            practiceQuestion = "Select the correct sentence:",
            practiceOptions = listOf(
                "He managed to finish the report.",
                "He managed finishing the report.",
                "He manage finish report.",
                "He managing finished report."
            ),
            correctOptionIndex = 0,
            practiceExplanation = "The verb 'manage' takes an infinitive: 'managed to finish'."
        ),
        LearnVocabWord(
            id = "v_patient",
            word = "Patient",
            pronunciation = "PAY-shuhnt",
            englishMeaning = "Able to accept delay or difficulty without becoming angry.",
            hindiMeaning = "धैर्यवान / सब्र रखने वाला",
            partOfSpeech = "adjective",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "Stay patient while waiting in the bank queue during lunch hours.",
                "A good teacher stays patient when a beginner makes mistakes.",
                "Learning fluent English takes patient daily practice."
            ),
            synonyms = listOf("calm", "tolerant"),
            antonyms = listOf("impatient", "restless"),
            commonMistake = "Use 'patient with someone', not 'patient on someone'.",
            practiceQuestion = "What is the opposite of 'Patient'?",
            practiceOptions = listOf("Calm", "Impatient", "Polite", "Helpful"),
            correctOptionIndex = 1,
            practiceExplanation = "Impatient means easily annoyed while waiting."
        ),
        LearnVocabWord(
            id = "v_improve",
            word = "Improve",
            pronunciation = "im-PROOV",
            englishMeaning = "To make or become better than before.",
            hindiMeaning = "सुधार करना / बेहतर बनाना",
            partOfSpeech = "verb",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "Reading aloud for ten minutes daily helps improve pronunciation.",
                "The new flyover has improved evening travel across the city.",
                "Her customer feedback scores improved after the training workshop."
            ),
            synonyms = listOf("enhance", "upgrade", "better"),
            antonyms = listOf("worsen", "decline"),
            commonMistake = "Never say 'improve more better'; 'improve' already means to make better.",
            practiceQuestion = "Which sentence is correct?",
            practiceOptions = listOf(
                "Practice will improve your English.",
                "Practice will improve more better your English.",
                "Practice will improving you English.",
                "Practice improved to English."
            ),
            correctOptionIndex = 0,
            practiceExplanation = "'Improve' already includes the meaning of 'better', so avoid double comparatives."
        ),
        LearnVocabWord(
            id = "v_genuine",
            word = "Genuine",
            pronunciation = "JEN-yoo-in",
            englishMeaning = "Real, honest, and sincere; not fake.",
            hindiMeaning = "असली / सच्चा / ईमानदार",
            partOfSpeech = "adjective",
            level = LearnLevel.BEGINNER.wire,
            examples = listOf(
                "Always check for a genuine bill before buying electronic items.",
                "His apology was genuine, so everyone forgave him quickly.",
                "She gave genuine advice about choosing a college course."
            ),
            synonyms = listOf("authentic", "sincere", "real"),
            antonyms = listOf("fake", "artificial"),
            commonMistake = "Pronounce it 'JEN-yoo-in', not 'gen-YOO-een'.",
            practiceQuestion = "What is the Hindi meaning of 'Genuine'?",
            practiceOptions = listOf("नकली", "असली / सच्चा", "महंगा", "कठोर"),
            correctOptionIndex = 1,
            practiceExplanation = "Genuine means authentic, honest, or real — असली / सच्चा."
        ),

        // --- INTERMEDIATE (7) ---
        LearnVocabWord(
            id = "v_hesitate",
            word = "Hesitate",
            pronunciation = "HEZ-i-tayt",
            englishMeaning = "To pause before saying or doing something because of uncertainty.",
            hindiMeaning = "हिचकिचाना / संकोच करना",
            partOfSpeech = "verb",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Do not hesitate to ask the bank clerk if a form field is unclear.",
                "He hesitated for a moment before speaking on the stage.",
                "Customers hesitate to buy when the price is not clearly listed."
            ),
            synonyms = listOf("pause", "waver"),
            antonyms = listOf("proceed", "act decisively"),
            commonMistake = "Use 'hesitate to ask', not 'hesitate for asking'.",
            practiceQuestion = "Do not ___ to call me if you need help.",
            practiceOptions = listOf("hesitate", "celebrate", "decorate", "estimate"),
            correctOptionIndex = 0,
            practiceExplanation = "'Do not hesitate to' is the standard polite expression."
        ),
        LearnVocabWord(
            id = "v_efficient",
            word = "Efficient",
            pronunciation = "i-FISH-uhnt",
            englishMeaning = "Achieving maximum productivity with minimum wasted effort or expense.",
            hindiMeaning = "कुशल / कार्यक्षम",
            partOfSpeech = "adjective",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Digital ticketing makes train travel much more efficient.",
                "She built an efficient Excel sheet that saved two hours every week.",
                "An efficient kitchen layout helps you cook faster on busy mornings."
            ),
            synonyms = listOf("productive", "streamlined"),
            antonyms = listOf("wasteful", "inefficient"),
            commonMistake = "'Efficient' means less waste; 'effective' means getting the desired result.",
            practiceQuestion = "Which word focuses on saving time and effort?",
            practiceOptions = listOf("Efficient", "Loud", "Sudden", "Random"),
            correctOptionIndex = 0,
            practiceExplanation = "Efficient means producing good output with minimal wasted resources."
        ),
        LearnVocabWord(
            id = "v_convenient",
            word = "Convenient",
            pronunciation = "kuhn-VEEN-yuhnt",
            englishMeaning = "Fitting in well with a person's needs, schedule, or comfort.",
            hindiMeaning = "सुविधाजनक / आरामदायक",
            partOfSpeech = "adjective",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Is 6 PM convenient for our family video call today?",
                "Online bill payment is convenient for working parents.",
                "We chose a hotel convenient to the airport."
            ),
            synonyms = listOf("handy", "suitable"),
            antonyms = listOf("inconvenient", "awkward"),
            commonMistake = "Say 'It is convenient for me', NOT 'I am convenient'.",
            practiceQuestion = "Which sentence is grammatically correct?",
            practiceOptions = listOf(
                "Tomorrow morning is convenient for me.",
                "I am convenient tomorrow morning.",
                "Convenient me tomorrow morning.",
                "I convenient for tomorrow."
            ),
            correctOptionIndex = 0,
            practiceExplanation = "A time, place, or method is convenient — not a person."
        ),
        LearnVocabWord(
            id = "v_encourage",
            word = "Encourage",
            pronunciation = "en-KUR-ij",
            englishMeaning = "To give someone support, confidence, or hope to keep going.",
            hindiMeaning = "प्रोत्साहित करना / हिम्मत बढ़ाना",
            partOfSpeech = "verb",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Good mentors encourage beginners to speak without fear of mistakes.",
                "Our team lead encouraged everyone to share ideas in the meeting.",
                "Parents should encourage healthy reading habits at home."
            ),
            synonyms = listOf("motivate", "support", "inspire"),
            antonyms = listOf("discourage", "deter"),
            commonMistake = "Follow 'encourage' with 'someone + to + verb'.",
            practiceQuestion = "What is the opposite of 'Encourage'?",
            practiceOptions = listOf("Support", "Discourage", "Invite", "Praise"),
            correctOptionIndex = 1,
            practiceExplanation = "Discourage means to reduce someone's confidence or enthusiasm."
        ),
        LearnVocabWord(
            id = "v_approach",
            word = "Approach",
            pronunciation = "uh-PROHCH",
            englishMeaning = "A way of dealing with a situation or problem; also to move closer.",
            hindiMeaning = "दृष्टिकोण / तरीका / पास आना",
            partOfSpeech = "noun / verb",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "A calm approach solves workplace disagreements faster than anger.",
                "As the festival approaches, train tickets sell out quickly.",
                "You can approach the help desk for platform details."
            ),
            synonyms = listOf("method", "strategy"),
            antonyms = listOf("retreat", "avoid"),
            commonMistake = "When used as a verb meaning 'come near', do not add 'to': 'approach the desk', not 'approach to the desk'.",
            practiceQuestion = "Choose the best Hindi meaning of 'Approach' (as a noun):",
            practiceOptions = listOf("तारीख", "तरीका / दृष्टिकोण", "कीमत", "कमरा"),
            correctOptionIndex = 1,
            practiceExplanation = "As a noun, 'approach' means method or way of handling a task."
        ),
        LearnVocabWord(
            id = "v_flexible",
            word = "Flexible",
            pronunciation = "FLEK-suh-buhl",
            englishMeaning = "Able to adjust easily to new situations or changing needs.",
            hindiMeaning = "लचीला / परिस्थिति के अनुसार ढलने वाला",
            partOfSpeech = "adjective",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Our company offers flexible working hours during exam season.",
                "Be flexible when travel plans change due to weather.",
                "A flexible study schedule helps working professionals stay consistent."
            ),
            synonyms = listOf("adaptable", "adjustable"),
            antonyms = listOf("rigid", "inflexible"),
            commonMistake = "Avoid saying 'flexible nature' repeatedly; use 'adaptable' for variety.",
            practiceQuestion = "Which word is the antonym of 'Flexible'?",
            practiceOptions = listOf("Rigid", "Smooth", "Easy", "Open"),
            correctOptionIndex = 0,
            practiceExplanation = "Rigid means stiff and unable to bend or adapt."
        ),
        LearnVocabWord(
            id = "v_awareness",
            word = "Awareness",
            pronunciation = "uh-WAIR-nuhs",
            englishMeaning = "Knowledge or understanding of a situation, habit, or issue.",
            hindiMeaning = "जागरूकता / समझ",
            partOfSpeech = "noun",
            level = LearnLevel.INTERMEDIATE.wire,
            examples = listOf(
                "Financial awareness helps young earners avoid unnecessary debt.",
                "Self-awareness makes you calmer during difficult conversations.",
                "Banks run cyber-safety awareness campaigns to prevent OTP scams."
            ),
            synonyms = listOf("consciousness", "mindfulness"),
            antonyms = listOf("ignorance", "obliviousness"),
            commonMistake = "'Awareness' is uncountable — do not write 'awarenesses'.",
            practiceQuestion = "Self-___ helps you understand your own emotions.",
            practiceOptions = listOf("awareness", "furniture", "ticket", "luggage"),
            correctOptionIndex = 0,
            practiceExplanation = "Self-awareness is recognizing one's thoughts, strengths, and triggers."
        ),

        // --- ADVANCED (7) ---
        LearnVocabWord(
            id = "v_discern",
            word = "Discern",
            pronunciation = "di-SURN",
            englishMeaning = "To recognize or perceive a subtle difference with clarity.",
            hindiMeaning = "परखना / स्पष्ट अंतर समझना",
            partOfSpeech = "verb",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "An experienced interviewer can discern genuine confidence from memorized answers.",
                "Through careful reading, you discern facts from biased opinions.",
                "It was difficult to discern the road sign through the morning fog."
            ),
            synonyms = listOf("distinguish", "perceive", "detect"),
            antonyms = listOf("overlook", "confuse"),
            commonMistake = "Pronounce the 'sc' as 's': 'di-SURN', not 'dis-KERN'.",
            practiceQuestion = "Choose the synonym of 'Discern':",
            practiceOptions = listOf("Distinguish", "Forget", "Delay", "Interrupt"),
            correctOptionIndex = 0,
            practiceExplanation = "To discern means to recognize or distinguish clearly."
        ),
        LearnVocabWord(
            id = "v_resilient",
            word = "Resilient",
            pronunciation = "ri-ZIL-yuhnt",
            englishMeaning = "Able to recover quickly from setbacks, stress, or difficult conditions.",
            hindiMeaning = "संकट से उबरने वाला / जुझारू",
            partOfSpeech = "adjective",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "Small business owners stayed remarkably resilient during the slow season.",
                "A resilient mindset treats failure as feedback rather than defeat.",
                "Building a resilient emergency fund protects your family during job shifts."
            ),
            synonyms = listOf("adaptable", "strong", "tough"),
            antonyms = listOf("fragile", "vulnerable"),
            commonMistake = "'Resilient' implies bouncing back, not simply refusing to feel pain.",
            practiceQuestion = "What is the opposite of 'Resilient'?",
            practiceOptions = listOf("Fragile", "Steady", "Brave", "Balanced"),
            correctOptionIndex = 0,
            practiceExplanation = "Fragile means easily broken or unable to recover from stress."
        ),
        LearnVocabWord(
            id = "v_articulate",
            word = "Articulate",
            pronunciation = "ar-TIK-yoo-luht",
            englishMeaning = "Able to express thoughts and feelings clearly and effectively.",
            hindiMeaning = "स्पष्ट वक्ता / साफ़ विचार व्यक्त करने वाला",
            partOfSpeech = "adjective / verb",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "She gave an articulate explanation of the project timeline to the client.",
                "Writing down key points helps you articulate your views in interviews.",
                "Articulate speakers use simple words instead of confusing jargon."
            ),
            synonyms = listOf("eloquent", "clear", "expressive"),
            antonyms = listOf("incoherent", "unclear"),
            commonMistake = "Notice stress: adjective ends with '-luht'; verb ends with '-layt'.",
            practiceQuestion = "An articulate speaker expresses ideas ___:",
            practiceOptions = listOf("clearly", "angrily", "secretly", "noisily"),
            correctOptionIndex = 0,
            practiceExplanation = "Articulate means expressing ideas clearly and effectively."
        ),
        LearnVocabWord(
            id = "v_integrity",
            word = "Integrity",
            pronunciation = "in-TEG-ri-tee",
            englishMeaning = "The quality of being honest and holding strong moral principles consistently.",
            hindiMeaning = "ईमानदारी / सत्यनिष्ठा",
            partOfSpeech = "noun",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "Customers trust professionals who act with integrity even when no one is watching.",
                "He protected the team's integrity by admitting the calculation error honestly.",
                "Financial integrity matters more than short-term profits."
            ),
            synonyms = listOf("honesty", "probity", "uprightness"),
            antonyms = listOf("dishonesty", "deceit"),
            commonMistake = "Do not use a plural form 'integrities' for moral honesty.",
            practiceQuestion = "Acting honestly even when unobserved shows:",
            practiceOptions = listOf("Integrity", "Laziness", "Hesitation", "Vanity"),
            correctOptionIndex = 0,
            practiceExplanation = "Integrity means consistent honesty and moral uprightness."
        ),
        LearnVocabWord(
            id = "v_prudent",
            word = "Prudent",
            pronunciation = "PROO-duhnt",
            englishMeaning = "Acting with or showing careful thought for the future.",
            hindiMeaning = "विवेकपूर्ण / दूरदर्शी",
            partOfSpeech = "adjective",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "It is prudent to keep six months of expenses in a liquid savings account.",
                "She made a prudent decision by comparing loan interest rates at three banks.",
                "A prudent leader listens before announcing big changes."
            ),
            synonyms = listOf("wise", "cautious", "judicious"),
            antonyms = listOf("reckless", "rash"),
            commonMistake = "'Prudent' means wisely careful, not overly fearful.",
            practiceQuestion = "Choose the antonym of 'Prudent':",
            practiceOptions = listOf("Reckless", "Thoughtful", "Calm", "Careful"),
            correctOptionIndex = 0,
            practiceExplanation = "Reckless means acting without thinking about future consequences."
        ),
        LearnVocabWord(
            id = "v_mitigate",
            word = "Mitigate",
            pronunciation = "MIT-i-gayt",
            englishMeaning = "To make something less severe, serious, or painful.",
            hindiMeaning = "कम करना / प्रभाव घटाना",
            partOfSpeech = "verb",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "Health insurance helps mitigate the financial shock of medical emergencies.",
                "Planting street trees can mitigate summer heat in Indian cities.",
                "Backup internet mitigates the risk of dropped calls during remote work."
            ),
            synonyms = listOf("alleviate", "reduce", "lessen"),
            antonyms = listOf("aggravate", "worsen"),
            commonMistake = "Do not use 'mitigate' for removing something completely; it means reducing severity.",
            practiceQuestion = "To mitigate a risk means to ___ it.",
            practiceOptions = listOf("reduce", "increase", "ignore", "celebrate"),
            correctOptionIndex = 0,
            practiceExplanation = "Mitigate means to lessen the severity or impact of something."
        ),
        LearnVocabWord(
            id = "v_equanimity",
            word = "Equanimity",
            pronunciation = "ee-kwuh-NIM-i-tee",
            englishMeaning = "Mental calmness and composure, especially in a difficult situation.",
            hindiMeaning = "समभाव / मानसिक संतुलन",
            partOfSpeech = "noun",
            level = LearnLevel.ADVANCED.wire,
            examples = listOf(
                "He faced both praise and criticism with quiet equanimity.",
                "Regular breathwork helps cultivate equanimity during stressful deadlines.",
                "In the Bhagavad Gita, samatva is often translated as equanimity."
            ),
            synonyms = listOf("composure", "serenity", "balance"),
            antonyms = listOf("agitation", "panic"),
            commonMistake = "Equanimity is calm balance, not lack of caring.",
            practiceQuestion = "Which word best matches 'समभाव / मानसिक संतुलन'?",
            practiceOptions = listOf("Equanimity", "Eagerness", "Curiosity", "Vanity"),
            correctOptionIndex = 0,
            practiceExplanation = "Equanimity means staying mentally balanced under both success and stress."
        )
    )

    val grammarLessons: List<LearnGrammarLesson> = listOf(
        LearnGrammarLesson(
            id = "g_b01_present_simple",
            chapterOrder = 1,
            topic = "Present Simple for Daily Habits",
            level = LearnLevel.BEGINNER.wire,
            englishExplanation = "Use Present Simple (base verb, or verb + s/es for he/she/it) for daily routines, universal facts, and fixed schedules.",
            hindiExplanation = "रोज़ की आदतों, सामान्य सच्चाई और तय समय-सारणी के लिए Present Simple (Verb + s/es) का उपयोग करें। जैसे: 'वह रोज़ सुबह टहलता है।'",
            rules = listOf(
                "I / You / We / They + base verb (e.g., I work, They read).",
                "He / She / It + verb + s/es (e.g., She works, He teaches).",
                "For negatives use do not / does not + base verb (no extra 's')."
            ),
            examples = listOf(
                "I drink warm water every morning.",
                "The train arrives at 7:15 AM.",
                "She does not skip her vocabulary revision."
            ),
            commonMistakes = listOf(
                "Wrong: She go to office. -> Right: She goes to office.",
                "Wrong: He does not likes tea. -> Right: He does not like tea."
            ),
            dailyApplications = listOf(
                "Describe your morning routine in 4 Present Simple sentences.",
                "Tell a friend when your workplace opens and closes."
            ),
            exercisePrompt = "Correct this sentence: 'Rohan do not eats spicy food.'",
            exerciseAnswer = "Rohan does not eat spicy food."
        ),
        LearnGrammarLesson(
            id = "g_b02_articles_a_an_the",
            chapterOrder = 2,
            topic = "Articles: A, An, and The",
            level = LearnLevel.BEGINNER.wire,
            englishExplanation = "Use 'a' before consonant sounds, 'an' before vowel sounds (a, e, i, o, u sound), and 'the' for specific or already-mentioned items.",
            hindiExplanation = "व्यंजन ध्वनि से पहले 'a', स्वर ध्वनि (sound) से पहले 'an' और किसी खास/पहले बताई गई चीज़ के लिए 'the' लगाएं। ध्यान दें: अक्षर नहीं, उच्चारण (sound) देखें।",
            rules = listOf(
                "Sound matters, not spelling: 'an hour' (silent h), 'a university' ('yu' sound).",
                "Use 'the' when both speaker and listener know which item is meant.",
                "No article before general plural nouns or most proper names (e.g., India, cricket)."
            ),
            examples = listOf(
                "I waited for an hour at the bus stop.",
                "She bought a uniform for school.",
                "Please close the window near your desk."
            ),
            commonMistakes = listOf(
                "Wrong: He is a honest man. -> Right: He is an honest man.",
                "Wrong: I live in the India. -> Right: I live in India."
            ),
            dailyApplications = listOf(
                "Check 'a/an' before words like honest, MBA, umbrella, and useful.",
                "Use 'the' when referring back to something mentioned earlier."
            ),
            exercisePrompt = "Fill in: 'She holds ___ MBA degree and works at ___ hospital.'",
            exerciseAnswer = "She holds an MBA degree and works at a hospital."
        ),
        LearnGrammarLesson(
            id = "g_i01_present_perfect",
            chapterOrder = 3,
            topic = "Present Perfect vs Past Simple",
            level = LearnLevel.INTERMEDIATE.wire,
            englishExplanation = "Use Present Perfect (have/has + V3) when time is unspecified or the result connects to now. Use Past Simple (V2) when a finished time (yesterday, last week, in 2022) is named.",
            hindiExplanation = "जब काम का समय न दिया हो या असर अभी जारी हो तो Present Perfect (have/has + V3) लगाएं। जब बीता समय साफ दिया हो (yesterday, 2022 में), तो Past Simple (V2) लगाएं।",
            rules = listOf(
                "Present Perfect: have/has + past participle (e.g., I have finished the report).",
                "Past Simple: verb-2 with finished time marker (e.g., I finished it yesterday).",
                "Never pair Present Perfect with 'yesterday', 'ago', or 'last night'."
            ),
            examples = listOf(
                "I have already paid the electricity bill.",
                "I paid the electricity bill yesterday.",
                "Have you visited Varanasi?"
            ),
            commonMistakes = listOf(
                "Wrong: I have met him yesterday. -> Right: I met him yesterday.",
                "Wrong: Did you ate lunch? -> Right: Did you eat lunch?"
            ),
            dailyApplications = listOf(
                "Share work updates: 'I have sent the invoice.'",
                "Tell stories about specific days: 'Last Sunday we visited our cousins.'"
            ),
            exercisePrompt = "Choose correct form: 'She (has called / called) me ten minutes ago.'",
            exerciseAnswer = "She called me ten minutes ago."
        ),
        LearnGrammarLesson(
            id = "g_i02_prepositions_time_place",
            chapterOrder = 4,
            topic = "Prepositions: In, On, At",
            level = LearnLevel.INTERMEDIATE.wire,
            englishExplanation = "Move from big to specific: IN (months, years, cities), ON (days, dates, surfaces), AT (exact clock time, exact point).",
            hindiExplanation = "बड़े से छोटे के क्रम में याद रखें: IN (महीना, साल, शहर), ON (दिन, तारीख, सतह), AT (सही समय, निश्चित जगह)।",
            rules = listOf(
                "Time: at 8:30 AM, on Monday / on 15 August, in July / in 2026.",
                "Place: at the gate, on the table, in Jaipur.",
                "Expressions: in the morning, in the evening, at night."
            ),
            examples = listOf(
                "Our meeting starts at 10 AM on Tuesday.",
                "My cousin lives in Pune.",
                "Keep the keys on the shelf near the door."
            ),
            commonMistakes = listOf(
                "Wrong: Call me in Monday. -> Right: Call me on Monday.",
                "Wrong: We met in the night at 9. -> Right: We met at night at 9."
            ),
            dailyApplications = listOf(
                "Always double-check prepositions in email meeting invites.",
                "Practice: at + time, on + day, in + month/year."
            ),
            exercisePrompt = "Fill in: 'We are flying ___ Mumbai ___ Friday ___ 6 AM.'",
            exerciseAnswer = "We are flying to Mumbai on Friday at 6 AM."
        ),
        LearnGrammarLesson(
            id = "g_a01_conditionals",
            chapterOrder = 5,
            topic = "Conditional Sentences (Zero, First & Second)",
            level = LearnLevel.ADVANCED.wire,
            englishExplanation = "Conditionals link a condition ('if' clause) with its result: Zero for facts, First for real future plans, Second for imaginary present/future situations.",
            hindiExplanation = "Conditionals शर्त और परिणाम को जोड़ते हैं: Zero (पक्का तथ्य), First (असली भविष्य की संभावना), Second (काल्पनिक स्थिति)।",
            rules = listOf(
                "Zero: If + Present, Present (If you heat ice, it melts).",
                "First: If + Present, will + base verb (If it rains, I will carry an umbrella).",
                "Second: If + Past, would + base verb (If I had more time, I would learn Sanskrit)."
            ),
            examples = listOf(
                "If you save regularly, your financial stress decreases.",
                "If you leave before 8 AM, you will avoid traffic.",
                "If I were the manager, I would simplify this process."
            ),
            commonMistakes = listOf(
                "Wrong: If it will rain, I will stay home. -> Right: If it rains, I will stay home.",
                "Wrong: If I would know, I told you. -> Right: If I knew, I would tell you."
            ),
            dailyApplications = listOf(
                "Negotiate schedules clearly using First Conditional.",
                "Think through hypothetical plans in interviews using Second Conditional."
            ),
            exercisePrompt = "Fix: 'If she will study daily, she will clear the exam.'",
            exerciseAnswer = "If she studies daily, she will clear the exam."
        ),
        LearnGrammarLesson(
            id = "g_a02_active_passive_voice",
            chapterOrder = 6,
            topic = "Active vs Passive Voice in Professional Writing",
            level = LearnLevel.ADVANCED.wire,
            englishExplanation = "Use Active Voice for clear, direct responsibility. Use Passive Voice when the action matters more than who performed it, or when the doer is unknown.",
            hindiExplanation = "साफ़ और सीधी ज़िम्मेदारी बताने के लिए Active Voice उपयोग करें। जब काम करने वाले से ज़्यादा काम महत्वपूर्ण हो, तब Passive Voice उपयोग करें।",
            rules = listOf(
                "Active: Subject + Verb + Object (The team fixed the bug).",
                "Passive: Object + be + V3 (+ by Subject) (The bug was fixed by the team).",
                "Prefer Active in emails for crisp accountability."
            ),
            examples = listOf(
                "Active: Our finance team approved the invoice today.",
                "Passive: The invoice was approved today.",
                "Passive: All parcels are inspected before dispatch."
            ),
            commonMistakes = listOf(
                "Wrong: The letter was wrote yesterday. -> Right: The letter was written yesterday.",
                "Avoid hiding behind passive voice when apologizing for a mistake."
            ),
            dailyApplications = listOf(
                "Write status updates in Active voice ('I resolved the issue').",
                "Use Passive for official notices ('Smoking is prohibited')."
            ),
            exercisePrompt = "Convert to Passive: 'The designer updated the banner.'",
            exerciseAnswer = "The banner was updated by the designer."
        )
    )

    val intellectualTopics: List<LearnIntellectualTopic> = listOf(
        LearnIntellectualTopic(
            id = "i_001_compound_interest",
            title = "The Power of Compound Interest",
            topicCategory = "Financial Literacy",
            level = LearnLevel.BEGINNER.wire,
            explanation = "Compound interest means you earn returns not only on your original money (principal), but also on previously earned returns. Over years, small consistent savings snowball significantly.",
            facts = listOf(
                "Simple interest grows in a straight line; compound interest grows exponentially.",
                "Rule of 72 estimates doubling time: divide 72 by the annual return rate.",
                "Starting 5 years earlier often beats investing double the amount later.",
                "Compounding works against you on unpaid credit card debt too.",
                "Inflation quietly reduces idle cash purchasing power every year."
            ),
            practicalApplication = "Estimate how long your savings take to double using 72 ÷ interest rate, and pay high-interest debt before chasing investments.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "Using the Rule of 72, roughly how many years does money take to double at 9% annual return?",
                    options = listOf("4 years", "8 years", "12 years", "18 years"),
                    correctOptionIndex = 1,
                    explanation = "72 ÷ 9 = 8 years approximately."
                )
            ),
            sourceReference = "NCERT Class 8 Mathematics — Comparing Quantities & Basic Personal Finance Principles"
        ),
        LearnIntellectualTopic(
            id = "i_002_confirmation_bias",
            title = "Confirmation Bias: Why We Trust What We Already Believe",
            topicCategory = "Psychology",
            level = LearnLevel.INTERMEDIATE.wire,
            explanation = "Confirmation bias is the brain's tendency to notice, remember, and believe information that supports existing beliefs while ignoring contradictory evidence.",
            facts = listOf(
                "Psychologist Peter Wason demonstrated the concept in the 1960s.",
                "Social media algorithms naturally amplify confirmation bias through recommendation loops.",
                "Smart people are still vulnerable because they find clever reasons to defend prior views.",
                "Seeking the strongest counter-argument reduces blind spots.",
                "Teams make better decisions when someone plays 'devil's advocate'."
            ),
            practicalApplication = "Before making a major career, health, or news judgment, write down two strong arguments against your own view.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "What is the best habit to reduce confirmation bias?",
                    options = listOf(
                        "Read only agreeing opinions",
                        "Look actively for strong counter-evidence",
                        "Decide immediately on emotion",
                        "Avoid checking sources"
                    ),
                    correctOptionIndex = 1,
                    explanation = "Actively checking credible opposing evidence balances your perspective."
                )
            ),
            sourceReference = "Daniel Kahneman, Thinking, Fast and Slow; Wason (1960)"
        ),
        LearnIntellectualTopic(
            id = "i_003_indus_valley_planning",
            title = "Urban Planning in the Indus Valley Civilization",
            topicCategory = "Indian History",
            level = LearnLevel.BEGINNER.wire,
            explanation = "Harappa, Mohenjo-daro, and Dholavira (c. 2600–1900 BCE) achieved remarkable civic planning with grid streets, covered drains, and standardized baked bricks.",
            facts = listOf(
                "Cities were typically divided into an elevated Citadel and a Lower Town.",
                "Bricks followed a remarkably uniform 1:2:4 height-width-length ratio.",
                "Most houses connected privately to covered street drainage channels.",
                "Dholavira in Gujarat engineered sophisticated rainwater harvesting reservoirs.",
                "Trade seals reached Mesopotamia (modern Iraq), showing long-distance commerce."
            ),
            practicalApplication = "Modern smart cities still prioritize the same three fundamentals: clean water, reliable drainage, and standardized infrastructure.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "Which Indus Valley site in Gujarat is famous for its rainwater reservoirs?",
                    options = listOf("Dholavira", "Nalanda", "Takshashila", "Hampi"),
                    correctOptionIndex = 0,
                    explanation = "Dholavira is renowned for its multi-layered rainwater harvesting reservoirs."
                )
            ),
            sourceReference = "Archaeological Survey of India (ASI) & NCERT Class 6/12 Ancient History"
        ),
        LearnIntellectualTopic(
            id = "i_004_active_listening",
            title = "Active Listening: The Most Underrated Communication Skill",
            topicCategory = "Communication",
            level = LearnLevel.BEGINNER.wire,
            explanation = "Most people wait for their turn to speak instead of truly understanding the speaker. Active listening means paying full attention, summarizing key meaning, and asking clarifying questions.",
            facts = listOf(
                "Interrupting breaks trust and makes speakers withhold key details.",
                "Paraphrasing ('So what I hear is...') catches misunderstandings early.",
                "Silence for two seconds after someone finishes often reveals deeper truth.",
                "Tone and eye contact carry strong emotional signals alongside words.",
                "Great negotiators and leaders speak less during discovery conversations."
            ),
            practicalApplication = "In your next conversation, wait until the other person completely finishes, summarize their point in one line, then share your reply.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "Which action demonstrates active listening?",
                    options = listOf(
                        "Checking your phone while nodding",
                        "Planning your comeback while they speak",
                        "Paraphrasing their main point to confirm understanding",
                        "Changing the topic quickly"
                    ),
                    correctOptionIndex = 2,
                    explanation = "Paraphrasing confirms that you genuinely understood the speaker."
                )
            ),
            sourceReference = "Carl Rogers & Richard Farson (1957), Active Listening"
        ),
        LearnIntellectualTopic(
            id = "i_005_first_principles",
            title = "First-Principles Thinking for Tough Problems",
            topicCategory = "Critical Thinking",
            level = LearnLevel.ADVANCED.wire,
            explanation = "Instead of copying how others solved something (reasoning by analogy), first-principles thinking breaks a problem down to its undeniable fundamental truths and builds upward.",
            facts = listOf(
                "Aristotle described a 'first principle' as the basic foundation from which a thing is known.",
                "Reasoning by analogy is faster for routine work; first principles excel for innovation.",
                "Start by listing hidden assumptions and questioning each with 'Why is this strictly true?'",
                "Separating physical/mathematical limits from social habits reveals new options.",
                "Complex budgets, study plans, and software systems simplify dramatically with this method."
            ),
            practicalApplication = "Pick one recurring problem (like low savings or slow study progress), break it into exact inputs/outputs, and challenge one assumption today.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "First-principles thinking starts by:",
                    options = listOf(
                        "Copying competitors blindly",
                        "Breaking a problem down to fundamental truths",
                        "Ignoring constraints entirely",
                        "Choosing the most popular trend"
                    ),
                    correctOptionIndex = 1,
                    explanation = "First-principles thinking rebuilds solutions from core verified facts."
                )
            ),
            sourceReference = "Aristotle, Metaphysics & Modern Critical Reasoning Frameworks"
        ),
        LearnIntellectualTopic(
            id = "i_006_sleep_memory",
            title = "How Sleep Consolidates Memory and Learning",
            topicCategory = "Science",
            level = LearnLevel.INTERMEDIATE.wire,
            explanation = "Memory is not cemented only while studying — during deep sleep and REM sleep, the brain replays and transfers fragile short-term memories into stable long-term storage.",
            facts = listOf(
                "Reviewing key words 15 minutes before sleep improves next-day recall.",
                "All-night cramming impairs attention, judgment, and retrieval speed.",
                "Adults generally function best with 7 to 9 hours of consistent sleep.",
                "Spaced repetition combined with sleep outperforms single marathon study sessions.",
                "Even brief daytime rest can stabilize newly learned skills."
            ),
            practicalApplication = "Revise your Daily 5 Words briefly before bed instead of scrolling social media, and wake up to a quick 2-minute recall check.",
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "When does the brain primarily consolidate new memories into long-term storage?",
                    options = listOf("During sleep", "During constant multitasking", "Only while drinking coffee", "During panic"),
                    correctOptionIndex = 0,
                    explanation = "Sleep cycles strengthen and stabilize newly learned information."
                )
            ),
            sourceReference = "Harvard Medical School — Division of Sleep Medicine Educational Resources"
        )
    )

    val sanatanLessons: List<LearnSanatanLesson> = listOf(
        LearnSanatanLesson(
            id = "s_001_gita_2_47",
            title = "Focus on Effort, Not Anxiety Over Results",
            sourceScripture = "Bhagavad Gita",
            reference = "Chapter 2, Verse 47",
            originalSanskrit = "कर्मण्येवाधिकारस्ते मा फलेषु कदाचन। मा कर्मफलहेतुर्भूर्मा ते सङ्गोऽस्त्वकर्मणि॥",
            hindiMeaning = "तुम्हारा अधिकार केवल कर्म करने में है, फल पर कभी नहीं। इसलिए फल की चिंता को कर्म का कारण मत बनाओ और न ही अकर्मण्यता (आलस्य) में लिप्त हो।",
            englishExplanation = "This verse teaches disciplined action (Nishkama Karma): invest full honesty and skill into the work within your control, without paralyzing anxiety about outcomes beyond your control — and never use detachment as an excuse for laziness.",
            commentaryNote = "Clearly separated: Original Sanskrit text above; Hindi/English translation summarizes the traditional meaning; Practical application below is modern interpretation.",
            practicalApplication = "Before an exam, interview, or tough workday, write down the 3 concrete actions fully under your control today and execute them calmly.",
            takeaways = listOf(
                "Own your effort completely; release obsessive worry over results.",
                "Detachment from outcomes is not apathy or inaction.",
                "Calm execution leads to higher consistency and sharper judgment."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "According to Bhagavad Gita 2.47, where does your primary right lie?",
                    options = listOf(
                        "Only in demanding guaranteed results",
                        "In performing your rightful action sincerely",
                        "In avoiding difficult work",
                        "In comparing rewards with others"
                    ),
                    correctOptionIndex = 1,
                    explanation = "Gita 2.47 emphasizes sincere duty/action without attachment to outcomes or laziness."
                )
            ),
            sourceEdition = "Bhagavad Gita — Standard Critical Edition (Gita Press / Traditional Sanskrit Text)",
            verified = true,
            level = LearnLevel.BEGINNER.wire
        ),
        LearnSanatanLesson(
            id = "s_002_gita_6_5",
            title = "Lift Yourself by Your Own Mind",
            sourceScripture = "Bhagavad Gita",
            reference = "Chapter 6, Verse 5",
            originalSanskrit = "उद्धरेदात्मनात्मानं नात्मानमवसादयेत्। आत्मैव ह्यात्मनो बन्धुरात्मैव रिपुरात्मनः॥",
            hindiMeaning = "मनुष्य को अपने मन/आत्मबल से स्वयं का उद्धार करना चाहिए, खुद को नीचे नहीं गिराना चाहिए। मन ही अपना सच्चा मित्र है और मन ही अपना शत्रु भी।",
            englishExplanation = "Self-mastery begins internally. A disciplined, honest mind supports your growth like a loyal friend; an undisciplined, negative, or impulsive mind sabotages your own peace like an enemy.",
            commentaryNote = "Original verse cited directly from Chapter 6 (Dhyana Yoga); modern reflection focuses on daily habit building.",
            practicalApplication = "Replace self-criticism after a setback with one constructive correction you will apply tomorrow morning.",
            takeaways = listOf(
                "Your greatest ally or obstacle often lives inside your own mind.",
                "Never demean or give up on yourself during slow progress.",
                "Daily self-discipline turns the mind into a steady friend."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "In Bhagavad Gita 6.5, what can act as both your friend and your enemy?",
                    options = listOf("The weather", "Your own mind/self", "Other cities", "Wealth alone"),
                    correctOptionIndex = 1,
                    explanation = "A trained mind is your friend; an untrained mind becomes your enemy."
                )
            ),
            sourceEdition = "Bhagavad Gita — Standard Critical Edition (Dhyana Yoga)",
            verified = true,
            level = LearnLevel.BEGINNER.wire
        ),
        LearnSanatanLesson(
            id = "s_003_yoga_1_2",
            title = "Stillness of the Restless Mind",
            sourceScripture = "Patanjali Yoga Sutras",
            reference = "Samadhi Pada, Sutra 1.2",
            originalSanskrit = "योगश्चित्तवृत्तिनिरोधः॥",
            hindiMeaning = "चित्त (मन) की अस्थिर वृत्तियों/तरंगों का शांत और स्थिर होना ही योग है।",
            englishExplanation = "Patanjali defines Yoga not merely as physical posture, but as learning to quiet the endless noise and reactive fluctuations of the mind so clarity and steadiness can emerge.",
            commentaryNote = "Classical definition from Patanjali's Yoga Sutras; modern reflection connects it to digital distraction.",
            practicalApplication = "Take 5 minutes daily away from notifications to sit upright, breathe naturally, and simply observe thoughts without chasing them.",
            takeaways = listOf(
                "Yoga fundamentally means steadiness of mind.",
                "Not every passing thought deserves an immediate reaction.",
                "Quiet attention sharpens memory, patience, and speech."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "How does Patanjali's Yoga Sutra 1.2 define Yoga?",
                    options = listOf(
                        "Only difficult stretching",
                        "Calming the fluctuations of the mind",
                        "Arguing loudly",
                        "Chasing constant stimulation"
                    ),
                    correctOptionIndex = 1,
                    explanation = "Citta-vritti-nirodhah refers to quieting mental fluctuations."
                )
            ),
            sourceEdition = "Patanjali Yoga Sutras — Traditional Samadhi Pada Text",
            verified = true,
            level = LearnLevel.INTERMEDIATE.wire
        ),
        LearnSanatanLesson(
            id = "s_004_isha_1",
            title = "Living with Gratitude and Non-Possessiveness",
            sourceScripture = "Isha Upanishad",
            reference = "Verse 1 (Shanti / Opening Mantra)",
            originalSanskrit = "ईशा वास्यमिदं सर्वं यत्किञ्च जगत्यां जगत्। तेन त्यक्तेन भुञ्जीथा मा गृधः कस्यस्विद्धनम्॥",
            hindiMeaning = "इस संसार में जो कुछ भी चलायमान है, वह सब ईश्वर से व्याप्त है। इसलिए त्याग और संतोष के भाव से उपयोग करो — किसी अन्य के धन का लोभ मत करो।",
            englishExplanation = "The opening mantra invites a life of stewardship rather than greed: enjoy what you need with gratitude and restraint, remembering that resources are shared trusts rather than objects of endless craving.",
            commentaryNote = "Traditional opening verse of the Isha Upanishad; practical takeaway emphasizes ethical contentment.",
            practicalApplication = "Practice gratitude for three things already present in your life before checking shopping apps or comparing possessions.",
            takeaways = listOf(
                "Use resources wisely with a spirit of stewardship, not greed.",
                "Contentment protects peace better than endless accumulation.",
                "Respecting others' rightful belongings strengthens social trust."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "What core attitude does Isha Upanishad Verse 1 warn against?",
                    options = listOf("Gratitude", "Greed for another's wealth", "Stewardship", "Humility"),
                    correctOptionIndex = 1,
                    explanation = "'Ma gridhah kasyasvid dhanam' warns against coveting others' wealth."
                )
            ),
            sourceEdition = "Isha Upanishad — Shukla Yajurveda Samhita Tradition",
            verified = true,
            level = LearnLevel.INTERMEDIATE.wire
        ),
        LearnSanatanLesson(
            id = "s_005_yoga_2_30",
            title = "The Five Yamas: Ethical Foundations",
            sourceScripture = "Patanjali Yoga Sutras",
            reference = "Sadhana Pada, Sutra 2.30",
            originalSanskrit = "अहिंसासत्यास्तेयब्रह्मचर्यापरिग्रहा यमाः॥",
            hindiMeaning = "अहिंसा, सत्य, अस्तेय (चोरी न करना), ब्रह्मचर्य (संयम), और अपरिग्रह (अनावश्यक संग्रह न करना) — ये पाँच यम हैं।",
            englishExplanation = "Before seeking higher spiritual focus, Patanjali grounds personal growth in five universal ethical vows: non-violence in thought/word/deed, truthfulness, non-stealing, disciplined energy, and non-hoarding.",
            commentaryNote = "Direct listing from Sadhana Pada 2.30; practical note applies them to everyday speech and digital conduct.",
            practicalApplication = "Choose one Yama for this week — for example, Satya (speak honestly without harsh exaggeration) — and review your day each night.",
            takeaways = listOf(
                "Inner peace requires ethical harmony with others.",
                "Non-violence includes avoiding cruel speech and needless hostility.",
                "Non-hoarding reduces mental clutter and comparison."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "Which of these is one of the five Yamas in Yoga Sutra 2.30?",
                    options = listOf("Satya (Truthfulness)", "Anger", "Jealousy", "Deceit"),
                    correctOptionIndex = 0,
                    explanation = "Ahimsa, Satya, Asteya, Brahmacharya, and Aparigraha form the five Yamas."
                )
            ),
            sourceEdition = "Patanjali Yoga Sutras — Traditional Sadhana Pada Text",
            verified = true,
            level = LearnLevel.ADVANCED.wire
        ),
        LearnSanatanLesson(
            id = "s_006_gita_2_20",
            title = "Steadiness Beyond Temporary Change",
            sourceScripture = "Bhagavad Gita",
            reference = "Chapter 2, Verse 20",
            originalSanskrit = "न जायते म्रियते वा कदाचिन्नायं भूत्वा भविता वा न भूयः। अजो नित्यः शाश्वतोऽयं पुराणो न हन्यते हन्यमाने शरीरे॥",
            hindiMeaning = "यह आत्मा न कभी जन्म लेती है और न कभी मरती है। यह अजन्मा, नित्य, शाश्वत और पुरातन है; शरीर के नष्ट होने पर भी यह नष्ट नहीं होती।",
            englishExplanation = "This philosophical verse distinguishes temporary external conditions from enduring inner consciousness, reminding a seeker to stay steady and courageous amidst life's inevitable changes.",
            commentaryNote = "Original verse from Sankhya Yoga (Bhagavad Gita 2.20); translation reflects classical Advaita/traditional reading.",
            practicalApplication = "When facing a stressful transition (job change, relocation, loss), pause and remember that temporary turbulence does not erase your core worth.",
            takeaways = listOf(
                "Recognize the difference between passing circumstances and inner resilience.",
                "Perspective reduces panic during uncertain seasons.",
                "Grounded clarity supports compassionate action."
            ),
            questions = listOf(
                LearnEmbeddedQuestion(
                    prompt = "Which chapter of the Bhagavad Gita contains verse 2.20?",
                    options = listOf("Chapter 2 (Sankhya Yoga)", "Chapter 10", "Chapter 18", "Chapter 1"),
                    correctOptionIndex = 0,
                    explanation = "Verse 2.20 belongs to Chapter 2, Sankhya Yoga."
                )
            ),
            sourceEdition = "Bhagavad Gita — Standard Critical Edition (Sankhya Yoga)",
            verified = true,
            level = LearnLevel.ADVANCED.wire
        )
    )

    val questionBank: List<LearnQuestion> = buildList {
        // Generate approved linked vocabulary questions covering all 5 weekly blueprint types
        vocabWords.forEachIndexed { idx, w ->
            val qType = when (idx % 5) {
                0 -> "meaning"
                1 -> "fill_blank"
                2 -> "synonym_antonym"
                3 -> "sentence_usage"
                else -> "hindi_to_english"
            }
            add(
                LearnQuestion(
                    id = "qv_${w.id}",
                    category = "vocab",
                    questionType = qType,
                    linkedItemId = w.id,
                    level = w.level,
                    prompt = when (qType) {
                        "hindi_to_english" -> "Which English word matches '${w.hindiMeaning}'?"
                        "fill_blank" -> "Choose the best word to fit the meaning: ${w.englishMeaning}"
                        "synonym_antonym" -> if (w.synonyms.isNotEmpty()) "Which word is closest in meaning to '${w.synonyms.first()}'?" else w.practiceQuestion
                        "sentence_usage" -> w.practiceQuestion.ifBlank { "Pick the word meaning: ${w.englishMeaning}" }
                        else -> "What does '${w.word}' mean?"
                    },
                    options = if (qType == "meaning") {
                        listOf(
                            w.englishMeaning.take(70),
                            "To ignore every responsibility intentionally",
                            "To speak angrily without listening",
                            "To cancel a plan at the last second"
                        )
                    } else if (qType == "hindi_to_english") {
                        val distractors = vocabWords.filter { it.id != w.id }.take(3).map { it.word }
                        (listOf(w.word) + distractors)
                    } else {
                        w.practiceOptions.ifEmpty { listOf(w.word, "Delay", "Ignore", "Cancel") }
                    },
                    correctOptionIndex = if (qType == "meaning" || qType == "hindi_to_english") 0 else w.correctOptionIndex,
                    explanation = "${w.word} (${w.hindiMeaning}): ${w.englishMeaning}"
                )
            )
        }

        // Approved Grammar Assessment questions tied strictly to completed chapters
        addAll(
            listOf(
                LearnQuestion(
                    id = "qg_01", category = "grammar", questionType = "correction", linkedItemId = "g_b01_present_simple",
                    level = LearnLevel.BEGINNER.wire,
                    prompt = "Choose the grammatically correct Present Simple sentence:",
                    options = listOf("He does not like cold tea.", "He does not likes cold tea.", "He do not likes cold tea.", "He not liking cold tea."),
                    correctOptionIndex = 0,
                    explanation = "Use 'does not' + base verb (no extra 's')."
                ),
                LearnQuestion(
                    id = "qg_02", category = "grammar", questionType = "fill_blank", linkedItemId = "g_b01_present_simple",
                    level = LearnLevel.BEGINNER.wire,
                    prompt = "The first metro ___ at 6:00 AM every day.",
                    options = listOf("starts", "start", "starting", "have start"),
                    correctOptionIndex = 0,
                    explanation = "Singular subject 'metro' takes verb + s in Present Simple."
                ),
                LearnQuestion(
                    id = "qg_03", category = "grammar", questionType = "fill_blank", linkedItemId = "g_b02_articles_a_an_the",
                    level = LearnLevel.BEGINNER.wire,
                    prompt = "He waited for ___ hour outside the clinic.",
                    options = listOf("an", "a", "the", "no article"),
                    correctOptionIndex = 0,
                    explanation = "'Hour' begins with a vowel sound (silent 'h'), so use 'an'."
                ),
                LearnQuestion(
                    id = "qg_04", category = "grammar", questionType = "error_id", linkedItemId = "g_i01_present_perfect",
                    level = LearnLevel.INTERMEDIATE.wire,
                    prompt = "Which sentence correctly uses Past Simple with a finished time?",
                    options = listOf("I met him yesterday.", "I have met him yesterday.", "I am met him yesterday.", "I meeting him yesterday."),
                    correctOptionIndex = 0,
                    explanation = "Never pair Present Perfect ('have met') with 'yesterday'."
                ),
                LearnQuestion(
                    id = "qg_05", category = "grammar", questionType = "fill_blank", linkedItemId = "g_i02_prepositions_time_place",
                    level = LearnLevel.INTERMEDIATE.wire,
                    prompt = "The workshop starts ___ 10 AM ___ Saturday.",
                    options = listOf("at / on", "in / at", "on / in", "at / in"),
                    correctOptionIndex = 0,
                    explanation = "Use 'at' for exact clock time and 'on' for days."
                ),
                LearnQuestion(
                    id = "qg_06", category = "grammar", questionType = "correction", linkedItemId = "g_a01_conditionals",
                    level = LearnLevel.ADVANCED.wire,
                    prompt = "Choose the correct First Conditional sentence:",
                    options = listOf(
                        "If it rains, I will carry an umbrella.",
                        "If it will rain, I will carry an umbrella.",
                        "If it raining, I carry umbrella.",
                        "If it rained, I will carry umbrella."
                    ),
                    correctOptionIndex = 0,
                    explanation = "First Conditional uses Present Simple in the 'if' clause and 'will' in the result."
                )
            )
        )

        // GK & Sanatan questions from embedded verified items
        intellectualTopics.forEach { t ->
            t.questions.forEachIndexed { idx, q ->
                add(
                    LearnQuestion(
                        id = "qgk_${t.id}_$idx",
                        category = "gk",
                        questionType = "mcq",
                        linkedItemId = t.id,
                        level = t.level,
                        prompt = q.prompt,
                        options = q.options,
                        correctOptionIndex = q.correctOptionIndex,
                        explanation = q.explanation
                    )
                )
            }
        }
        sanatanLessons.forEach { s ->
            s.questions.forEachIndexed { idx, q ->
                add(
                    LearnQuestion(
                        id = "qs_${s.id}_$idx",
                        category = "sanatan",
                        questionType = "mcq",
                        linkedItemId = s.id,
                        level = s.level,
                        prompt = q.prompt,
                        options = q.options,
                        correctOptionIndex = q.correctOptionIndex,
                        explanation = q.explanation
                    )
                )
            }
        }
    }

    val sources: List<LearnSourceRef> = listOf(
        LearnSourceRef(
            id = "src_gita",
            title = "Bhagavad Gita",
            category = "Sanatan Wisdom",
            authorOrEdition = "Traditional Sanskrit Text / Gita Press Reference",
            notes = "Only verified chapter and verse references are included."
        ),
        LearnSourceRef(
            id = "src_yoga_sutras",
            title = "Patanjali Yoga Sutras",
            category = "Sanatan Wisdom",
            authorOrEdition = "Classical Samadhi & Sadhana Pada",
            notes = "Original Sanskrit sutras separated from modern application notes."
        ),
        LearnSourceRef(
            id = "src_isha",
            title = "Isha Upanishad",
            category = "Sanatan Wisdom",
            authorOrEdition = "Shukla Yajurveda Samhita Tradition",
            notes = "Verified opening mantra."
        ),
        LearnSourceRef(
            id = "src_ncert",
            title = "NCERT Core Textbooks",
            category = "Intellectual Learning",
            authorOrEdition = "History, Mathematics & Science Foundations",
            notes = "Used for Indus Valley planning and compounding concepts."
        )
    )
}
