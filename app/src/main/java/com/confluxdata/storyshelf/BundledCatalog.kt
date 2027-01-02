package com.confluxdata.storyshelf

import java.util.UUID

data class CatalogEdition(val title: String, val text: String)
data class CatalogStory(val id: String, val art: String, val minimumAge: Int, val credit: String,
    val sourceUrl: String?, val english: CatalogEdition?, val marathi: CatalogEdition?,
    val contentNote: String? = null, val estimatedMinutes: IntRange? = null,
    val hindi: CatalogEdition? = null, val maximumAge: Int = 17) {
    fun supports(language: StoryLanguage) = (language == StoryLanguage.ENGLISH && english != null) || (language == StoryLanguage.MARATHI && marathi != null) || (language == StoryLanguage.HINDI && hindi != null)
    fun edition(language: StoryLanguage): CatalogEdition = when (language) {
        StoryLanguage.ENGLISH -> requireNotNull(english) { "This story is available in Marathi only." }
        StoryLanguage.MARATHI -> requireNotNull(marathi) { "This story is available in English only." }
        StoryLanguage.HINDI -> requireNotNull(hindi) { "This story is not available in Hindi." }
    }
    fun available(profile: ChildProfile?, language: StoryLanguage = StoryLanguage.ENGLISH) = supports(language) &&
        (profile == null || (profile.ageFrom ?: 0) >= minimumAge)
    fun savedId(profile: String, language: StoryLanguage) = BundledCatalog.stableId("story/$profile/$id/${language.tag}/1")
}
data class CatalogCollection(val id: String, val title: String, val subtitle: String, val art: String, val storyIds: List<String>)

/** Bundled text only: never downloads content, opens a URL or invokes a model. Edition 1 is immutable. */
object BundledCatalog {
    val languages by lazy { listOf(StoryLanguage.ENGLISH, StoryLanguage.MARATHI) +
        if (PublisherCatalog.stories.any { it.supports(StoryLanguage.HINDI) }) listOf(StoryLanguage.HINDI) else emptyList() }
    fun shelfLanguage(tag: String, preferred: StoryLanguage) = languages.firstOrNull { it.tag == tag }
        ?: preferred.takeIf { it in languages } ?: StoryLanguage.ENGLISH
    private const val RAMA = "Original BookBunny adaptation (2026), based on Valmiki's Ramayana, R. T. H. Griffith translation (1870–1874). A gentle abridgment; traditions have other versions."
    private const val MAHA = "Original BookBunny adaptation (2026), based on the Mahabharata, Kisari Mohan Ganguli translation (1883–1896), Volume 1. A gentle abridgment; traditions have other versions."
    private const val FABLE = "Original BookBunny adaptation (2026), based on Aesop's fables, George Fyler Townsend translation (1867)."
    private val starterStories = listOf(
        CatalogStory("rama-bow", "ramayana", 5, RAMA, "https://www.gutenberg.org/ebooks/24869",
            CatalogEdition("Rama and the Great Bow", """
                In Mithila, a great bow rested in a long chest. Visitors had come to see whether anyone could lift it. Rama arrived with his brother Lakshmana and their teacher, Vishvamitra.

                Rama waited while the attendants opened the chest. He did not hurry to show how strong he was. First he looked at his teacher. Vishvamitra nodded.

                Carefully, Rama lifted the bow. The hall grew quiet. As he bent it, a mighty crack rang out. The old bow had broken!

                Lakshmana stared. Then the astonished visitors began to cheer. King Janaka welcomed Rama warmly. Sita, Janaka's daughter, brought a garland of flowers.

                Rama bowed to the elders. Even with everyone watching, he remembered the people who had helped him learn.

                That evening, Lakshmana wanted to hear every little detail again. Rama smiled. The loudest moment of the day had begun with a quiet moment of listening.
            """.trimIndent()), CatalogEdition("राम आणि मोठे धनुष्य", """
                मिथिला नगरीत एका लांब पेटीत एक मोठे धनुष्य ठेवले होते. ते कोण उचलू शकेल, हे पाहण्यासाठी अनेक पाहुणे जमले होते. राम, लक्ष्मण आणि त्यांचे गुरू विश्वामित्रही तिथे आले.

                सेवकांनी पेटी उघडली. राम पुढे आला, पण त्याने घाई केली नाही. आधी त्याने गुरूंकडे पाहिले. विश्वामित्रांनी होकार दिला.

                रामाने सावकाश धनुष्य उचलले. सगळा दरबार शांत झाला. रामाने धनुष्य वाकवले आणि कडाड असा मोठा आवाज झाला. जुने धनुष्य मोडले होते!

                लक्ष्मण आश्चर्याने पाहत राहिला. मग सगळ्यांनी आनंदाने टाळ्या वाजवल्या. राजा जनकांनी रामाचे स्वागत केले. जनकांची मुलगी सीता फुलांची माळ घेऊन आली.

                रामाने मोठ्यांना नमस्कार केला. एवढे कौतुक झाले तरी शिकवणाऱ्या गुरूंची आठवण त्याला होती.

                संध्याकाळी लक्ष्मणाने पुन्हा त्या धनुष्याची गोष्ट विचारली. राम हसला. दिवसातील एवढ्या मोठ्या आवाजाची सुरुवात शांतपणे ऐकण्यापासून झाली होती.
            """.trimIndent())),
        CatalogStory("hanuman-leap", "hanuman", 5, RAMA, "https://www.gutenberg.org/ebooks/24869",
            CatalogEdition("Hanuman's Great Leap", """
                At the edge of the sea, Hanuman and his friends looked across the water. Sita was far away in Lanka. Someone needed to find her and carry Rama's message.

                Hanuman listened to the waves. The sea looked very wide. His friend Jambavan reminded him of the strength he already had.

                Hanuman stood tall. He remembered his promise to help. Then he sprang from the hill and sailed through the sky.

                Clouds brushed past him. Far below, the water shone like a blue cloth. He kept his purpose in mind, even when the journey felt long.

                In Lanka, Hanuman found Sita in a garden. He spoke gently and showed her Rama's ring. Now she knew that a friend had come with news.

                Hanuman had crossed a sea, but he had not done it just to show his strength. He had made the leap so that someone far from home would know she was not alone.
            """.trimIndent()), CatalogEdition("हनुमानाची मोठी उडी", """
                समुद्राच्या किनाऱ्यावर हनुमान आणि त्याचे मित्र उभे होते. सीता दूर लंकेत होती. तिचा शोध घेऊन रामाचा निरोप कोण पोहोचवणार?

                हनुमानाने लाटांकडे पाहिले. समुद्र खूप मोठा वाटत होता. त्याचा मित्र जांबवान म्हणाला, “तुझ्यात खूप बळ आहे. त्याची आठवण ठेव.”

                हनुमान ताठ उभा राहिला. त्याला मदतीचे वचन आठवले. मग त्याने डोंगरावरून मोठी उडी घेतली.

                तो ढगांमधून पुढे जात होता. खाली पाणी निळ्या कापडासारखे चमकत होते. प्रवास मोठा होता, तरी त्याला आपले काम आठवत होते.

                लंकेतील एका बागेत त्याला सीता दिसली. हनुमानाने शांतपणे रामाचा निरोप सांगितला आणि रामाची अंगठी दाखवली. आपल्यासाठी एक मित्र आला आहे, हे सीतेला समजले.

                हनुमानाने फक्त बळ दाखवण्यासाठी समुद्र ओलांडला नव्हता. घरापासून दूर असलेल्या सीतेला धीर देण्यासाठी त्याने ती मोठी उडी घेतली होती.
            """.trimIndent())),
        CatalogStory("rama-home", "lamps", 5, RAMA, "https://www.gutenberg.org/ebooks/24869",
            CatalogEdition("Rama Comes Home", """
                After a long time away, Rama was coming back to Ayodhya. Sita and Lakshmana were with him. The news travelled quickly from one street to the next.

                Bharata went out to welcome his brother. For years he had cared for the kingdom while he waited for Rama's return. Now the waiting was over.

                People decorated their homes with flowers. The roads filled with neighbours who wanted to see the travellers. There were happy greetings and so many familiar faces.

                Rama stepped forward to meet Bharata. Before the grand celebrations, the brothers held each other close.

                Sita looked at the welcoming streets. Lakshmana smiled at the crowd. After such a long journey, they were finally home.

                Later there would be a great ceremony. But this first moment needed no grand words: a family was together again, and a whole city was glad.
            """.trimIndent()), CatalogEdition("राम घरी परतला", """
                खूप दिवसांनी राम अयोध्येला परत येत होता. त्याच्यासोबत सीता आणि लक्ष्मण होते. एका रस्त्यावरून दुसऱ्या रस्त्यावर ही आनंदाची बातमी पोहोचली.

                भरत भावाच्या स्वागतासाठी पुढे गेला. राम परत येईपर्यंत त्याने राज्याची काळजी घेतली होती. आता त्याची वाट पाहणे संपले होते.

                लोकांनी घरे फुलांनी सजवली. प्रवाशांना पाहण्यासाठी शेजारी रस्त्यांवर जमले. सगळीकडे आनंदाचे आवाज आणि ओळखीचे चेहरे दिसत होते.

                राम भरताला भेटण्यासाठी पुढे आला. मोठा समारंभ सुरू होण्याआधी दोन्ही भावांनी एकमेकांना मिठी मारली.

                सीतेने सजवलेल्या रस्त्यांकडे पाहिले. लक्ष्मण लोकांकडे पाहून हसला. लांबच्या प्रवासानंतर ते घरी आले होते.

                नंतर मोठा समारंभ होणार होता. पण या पहिल्या क्षणासाठी मोठे शब्द नको होते. कुटुंब पुन्हा एकत्र आले होते आणि सगळी नगरी आनंदात होती.
            """.trimIndent())),
        CatalogStory("maha-aim", "mahabharata", 6, MAHA + " Adi Parva, sections CXXXIV–CXXXV; the target is a wooden bird's head.", "https://www.gutenberg.org/ebooks/15474",
            CatalogEdition("Arjuna Learns to Focus", """
                Drona placed a wooden bird high in a tree. His students gathered below for a lesson in careful attention.

                One by one, he asked them to look at the bird. “What do you see?” he asked.

                A student could see the tree, its branches, the teacher and the other students. Drona asked him to step aside. Then it was Arjuna's turn.

                “Can you see the tree?” Drona asked.

                Arjuna kept his gaze steady. He said he could see the bird. When his teacher asked again, Arjuna explained that he could see only its head.

                The rustling leaves and waiting friends were still there. Arjuna had simply given his attention to one small part of the world.

                Drona was pleased. The important part of the lesson had happened before the practice shot: Arjuna had learned how to notice what mattered for the task in front of him.
            """.trimIndent()), CatalogEdition("अर्जुनाचे एकाग्र लक्ष", """
                द्रोणाचार्यांनी झाडाच्या उंच फांदीवर एक लाकडी पक्षी ठेवला. नीट लक्ष देण्याचा धडा शिकण्यासाठी सगळे विद्यार्थी खाली जमले.

                द्रोणाचार्यांनी एकेका विद्यार्थ्याला विचारले, “तुला काय दिसते?”

                एका विद्यार्थ्याला झाड, फांद्या, गुरू आणि मित्र दिसत होते. गुरूंनी त्याला थोडे बाजूला उभे राहायला सांगितले. मग अर्जुनाची पाळी आली.

                “तुला झाड दिसते का?” गुरूंनी विचारले.

                अर्जुन एकटक पाहत होता. त्याला पक्षी दिसत होता. गुरूंनी पुन्हा विचारल्यावर तो म्हणाला, “आता मला फक्त पक्ष्याचे डोके दिसते.”

                आजूबाजूची पाने हलत होती. मित्रही तिथेच होते. पण अर्जुनाने आपले लक्ष एका लहान गोष्टीवर ठेवले होते.

                द्रोणाचार्य आनंदी झाले. सरावातील नेम धरण्याआधीच अर्जुनाने महत्त्वाचा धडा शिकला होता. समोरच्या कामासाठी कशाकडे लक्ष द्यायचे, हे त्याला कळले होते.
            """.trimIndent())),
        CatalogStory("maha-bhima", "hanuman", 5, MAHA + " Vana Parva: Bhima meets Hanuman.", "https://www.gutenberg.org/ebooks/15474",
            CatalogEdition("Bhima Meets Hanuman", """
                Bhima was walking through a forest when he found a monkey resting across the path. The monkey's tail lay right where Bhima wanted to step.

                “Please move your tail,” Bhima said. The monkey replied that he was tired. Perhaps Bhima could gently move it instead?

                Bhima was very strong. This should be easy, he thought. He bent down and tried to lift the tail. It would not move.

                He tried again, carefully this time. Still nothing! Bhima stopped and looked at the quiet monkey with new respect.

                “Who are you?” he asked politely.

                The monkey was Hanuman. He had given Bhima a surprising lesson. Bhima greeted him warmly, and the two spoke as brothers.

                When Bhima continued along the path, the forest looked just as it had before. But he walked a little differently: there was more to learn about others than a first glance could ever tell him.
            """.trimIndent()), CatalogEdition("भीम आणि हनुमानाची भेट", """
                भीम जंगलातून चालला होता. वाटेत एक वानर आराम करत होते. त्याची शेपटी वाटेवर पसरली होती.

                “कृपया शेपटी बाजूला घ्याल का?” भीमाने विचारले. वानर म्हणाले, “मी थकलो आहे. तूच ती हळूच बाजूला करशील का?”

                भीम खूप बलवान होता. त्याला वाटले, हे तर सोपे काम आहे. तो वाकला आणि त्याने शेपटी उचलण्याचा प्रयत्न केला. पण ती हलेना!

                भीमाने पुन्हा नीट प्रयत्न केला. तरीही शेपटी हलली नाही. तो थांबला. आता तो त्या शांत वानराकडे आदराने पाहत होता.

                “आपण कोण आहात?” त्याने नम्रपणे विचारले.

                ते हनुमान होते. भीमाला एक आश्चर्यकारक धडा मिळाला होता. त्याने आनंदाने नमस्कार केला. दोघांनी भावांप्रमाणे गप्पा मारल्या.

                पुढे जाताना जंगल तसेच दिसत होते. पण भीमाच्या मनात नवा विचार होता. एखाद्याकडे नुसते पाहून त्याच्याबद्दल सगळे समजत नाही. आपल्याला नेहमी काहीतरी शिकता येते.
            """.trimIndent())),
        CatalogStory("ganapati-world", "ganapati", 3,
            "Original BookBunny family retelling (2026), inspired by traditional Ganapati folklore. W. J. Wilkins, Hindu Mythology (1882), Kartikeya chapter, documents the brothers' world-circuit challenge. Our family dialogue and gentle ending are imaginative, not a scripture translation; other versions differ.",
            "https://archive.org/details/hindumythologyve00wilk/page/280/mode/2up",
            CatalogEdition("Ganapati's Whole World", """
                Ganapati and his brother Kartikeya were given a challenge: travel around the world. Kartikeya set off on his peacock. There were mountains and rivers to see!

                Ganapati stayed still for a moment. His mouse was small, and the world was very big. He looked at his mother Parvati and his father Shiva.

                Then an idea came to him. He walked carefully around them and bowed.

                “Why have you come back so soon?” they asked.

                Ganapati explained that they were his world. They had cared for him, taught him and helped him discover new things. Walking around them was his way of showing love.

                Parvati and Shiva smiled at his thoughtful answer. Ganapati had found a different way to understand the challenge.

                His journey had been short, but his idea was big. Sometimes, before setting off very fast, it helps to stop, look around and think.
            """.trimIndent()), CatalogEdition("गणपतीचे सारे जग", """
                गणपती आणि त्याचा भाऊ कार्तिकेय यांना एक काम दिले होते. जगाला प्रदक्षिणा घालून यायचे! कार्तिकेय मोरावर बसून निघाला. त्याला डोंगर आणि नद्या पाहायच्या होत्या.

                गणपती थोडा वेळ शांत उभा राहिला. त्याचा उंदीर छोटा होता आणि जग खूप मोठे होते. त्याने आई पार्वती आणि बाबा शंकर यांच्याकडे पाहिले.

                त्याला एक कल्पना सुचली. त्याने आईबाबांभोवती सावकाश प्रदक्षिणा घातली आणि नमस्कार केला.

                “इतक्या लवकर कसा परत आलास?” त्यांनी विचारले.

                गणपती म्हणाला, “तुम्हीच माझे जग आहात. तुम्ही माझी काळजी घेता, मला शिकवता आणि नव्या गोष्टी समजायला मदत करता.”

                त्याचे विचार ऐकून आईबाबा हसले. गणपतीने त्या कामाचा वेगळा अर्थ समजून घेतला होता.

                त्याचा प्रवास छोटा होता, पण कल्पना मोठी होती. खूप वेगाने धावण्याआधी थोडे थांबून, आजूबाजूला पाहून विचार केला तर आपल्यालाही नवा मार्ग सापडू शकतो.
            """.trimIndent())),
        CatalogStory("fable-crow", "crow", 3, FABLE + " The Crow and the Pitcher.", "https://www.gutenberg.org/ebooks/21",
            CatalogEdition("The Crow and the Pitcher", """
                A thirsty crow found a pitcher beside a garden wall. There was water inside, but it was too far down for her beak to reach.

                She stretched her neck. No luck. She walked around the pitcher and looked again. It was too heavy to tip over.

                Then she noticed some little pebbles on the ground. She picked up one pebble and dropped it into the pitcher. Plip!

                The water moved a tiny bit higher. She dropped in another pebble. Plip! Then another.

                The crow worked patiently, one small pebble at a time. Soon the water had risen high enough for her to drink.

                She took a cool sip, shook out her feathers and rested on the wall. The pitcher had seemed impossible at first. A careful look and a little idea had made all the difference.
            """.trimIndent()), CatalogEdition("कावळी आणि पाण्याचा घडा", """
                तहानलेल्या कावळीला बागेच्या भिंतीजवळ एक घडा दिसला. घड्यात पाणी होते, पण ते खूप खाली होते. तिची चोच पाण्यापर्यंत पोहोचेना.

                तिने मान लांब केली. तरीही पाणी मिळाले नाही. तिने घड्याभोवती फिरून पाहिले. घडा ढकलायला खूप जड होता.

                तेवढ्यात तिला जमिनीवर छोटे खडे दिसले. तिने एक खडा चोचीत घेतला आणि घड्यात टाकला. टप!

                पाणी थोडे वर आले. तिने आणखी एक खडा टाकला. टप! मग आणखी एक.

                कावळी एकेक छोटा खडा घड्यात टाकत राहिली. थोड्या वेळाने पाणी वर आले. आता तिची चोच पाण्यापर्यंत पोहोचत होती.

                तिने थंड पाणी प्यायले. मग पंख झटकून ती भिंतीवर बसली. आधी खूप अवघड वाटणारे काम पूर्ण झाले होते. नीट पाहिल्यावर सुचलेली छोटी कल्पना तिच्या उपयोगी पडली होती.
            """.trimIndent())),
        CatalogStory("fable-race", "tortoise", 3, FABLE + " The Hare and the Tortoise.", "https://www.gutenberg.org/ebooks/21",
            CatalogEdition("The Hare and the Tortoise", """
                The hare could run very fast. The tortoise walked slowly. One morning they agreed to race to a tree at the far end of the path.

                Off went the hare! He was soon so far ahead that he could not see the tortoise. There was a shady patch of grass nearby. He decided to rest for a moment.

                The tortoise kept walking. Step, step, step. She passed a flower, a stone and the shady grass where the hare was sleeping.

                When the hare woke up, he jumped to his feet. The tortoise was nearly at the tree! He ran as fast as he could.

                But the tortoise reached the finish first. She had not hurried or stopped trying. She had simply taken the next step, and then the next.

                The hare caught his breath beside her. Being quick was useful, he had learned. Finishing what you started mattered too.
            """.trimIndent()), CatalogEdition("ससा आणि कासव", """
                ससा खूप वेगाने धावायचा. कासव हळूहळू चालायचे. एका सकाळी त्यांनी वाटेच्या शेवटी असलेल्या झाडापर्यंत शर्यत लावायचे ठरवले.

                ससा धावत सुटला! तो इतका पुढे गेला की त्याला कासव दिसेनासे झाले. जवळच मऊ गवताची सावली होती. सशाने थोडा आराम करायचे ठरवले.

                कासव चालत राहिले. एक पाऊल, मग दुसरे पाऊल. वाटेत फूल आले, खडा आला आणि झोपलेला ससाही मागे राहिला.

                ससा जागा झाला, तेव्हा कासव झाडाजवळ पोहोचले होते! ससा उठला आणि जोरात धावू लागला.

                पण कासव आधीच झाडापाशी पोहोचले. त्याने घाई केली नव्हती. प्रयत्नही सोडला नव्हता. ते फक्त एकेक पाऊल पुढे टाकत राहिले होते.

                ससा कासवाजवळ येऊन थांबला. वेगाने धावता येणे चांगले होतेच. पण सुरू केलेले काम पूर्ण करणेही तितकेच महत्त्वाचे आहे, हे त्याला समजले होते.
            """.trimIndent())),
        CatalogStory("little-rabbit", "rabbit", 1, "Original BookBunny story (2026).", null,
            CatalogEdition("Little Rabbit's Good Night", """
                Little Rabbit sees the moon. It is round and bright.

                “Good night, moon,” says Little Rabbit.

                A bird is quiet in its nest. “Good night, bird.”

                The flowers close their petals. “Good night, flowers.”

                Little Rabbit has a cosy bed too. He curls up beside his soft blanket.

                One small yawn. One warm cuddle. The moon shines outside.

                Good night, Little Rabbit.
            """.trimIndent()), CatalogEdition("छोट्या सशाची शुभरात्र", """
                छोट्या सशाला चंद्र दिसतो. तो गोल आहे. तो छान चमकतो.

                “शुभरात्र, चांदोबा,” छोटा ससा म्हणतो.

                पक्षी घरट्यात शांत बसला आहे. “शुभरात्र, पाखरा.”

                फुले पाकळ्या मिटतात. “शुभरात्र, फुलांनो.”

                छोट्या सशाचीही मऊ गादी आहे. तो आपल्या पांघरुणात शिरतो.

                एक छोटी जांभई. एक प्रेमाची मिठी. बाहेर चंद्र चमकत आहे.

                शुभरात्र, छोट्या सशा.
            """.trimIndent())),
        CatalogStory("little-duck", "duck", 1, "Original BookBunny story (2026).", null,
            CatalogEdition("Duck's Little Puddle", """
                Drip, drop. The rain has stopped.

                Little Duck finds a puddle. She puts one foot in. Splish!

                She puts the other foot in. Splash!

                A leaf floats past. Little Duck watches it turn, slowly, slowly.

                Her friend comes to the edge. There is room for two.

                Splish, splash. Two little ducks, one little puddle.

                Then they waddle home together. Drip, drop, go their toes.
            """.trimIndent()), CatalogEdition("बदकाचे छोटे डबके", """
                टप, टप. पाऊस थांबला आहे.

                छोट्या बदकाला डबके दिसते. ती एक पाय पाण्यात ठेवते. छप!

                मग दुसरा पाय ठेवते. छपाक!

                एक पान पाण्यावर तरंगते. बदक ते पाहते. पान हळूहळू गोल फिरते.

                तिची मैत्रीण काठावर येते. दोघींसाठी जागा आहे.

                छप, छपाक! दोन छोटी बदके आणि एक छोटे डबके.

                मग दोघी मिळून घरी जातात. त्यांच्या पायांवरून पाणी टपकते. टप, टप!
            """.trimIndent())),
    ) + RamayanaPilots.stories + PublisherRamayanaSeries.stories
    val stories by lazy { (starterStories + PublisherCatalog.stories).distinctBy { it.id } }
    val featuredStories by lazy { (starterStories + PublisherCatalog.currentStories).distinctBy { it.id } }
    val collections by lazy { (PublisherCatalog.snapshot.collections + (if (PublisherRamayanaSeries.stories.isEmpty()) emptyList() else listOf(
        CatalogCollection("ramayana-series-v1", "Ramayana · 21 stories", "The reviewed Marathi series · Read or listen in order", "ramayana", PublisherRamayanaSeries.stories.map { it.id })
    )) + listOf(
        CatalogCollection("ramayana-long-v1", "Ramayana · Longer stories", "Three English adventures · about 4–5 minutes each", "ramayana", RamayanaPilots.stories.map { it.id }),
        CatalogCollection("ramayana", "Ramayana", "Journeys, friendship and coming home", "ramayana", listOf("rama-bow", "hanuman-leap", "rama-home")),
        CatalogCollection("mahabharata", "Mahabharata", "Small lessons from a great epic", "mahabharata", listOf("maha-aim", "maha-bhima")),
        CatalogCollection("hanuman", "Hanuman", "A strong friend with a caring heart", "hanuman", listOf("hanuman-leap", "maha-bhima")),
        CatalogCollection("ganapati", "Ganapati", "A little pause. A wonderful idea.", "ganapati", listOf("ganapati-world")),
        CatalogCollection("animals", "Animal tales", "Little friends, big discoveries", "crow", listOf("little-rabbit", "little-duck", "fable-crow", "fable-race")),
    )).distinctBy { it.id } }
    fun story(id: String) = stories.first { it.id == id }
    fun collection(id: String) = collections.first { it.id == id }
    fun available(collection: CatalogCollection, profile: ChildProfile?, language: StoryLanguage = StoryLanguage.ENGLISH) =
        collection.storyIds.map(::story).filter { it.available(profile, language) }
    fun stableId(value: String): String = UUID.nameUUIDFromBytes("bookbunny/catalog/$value".toByteArray(Charsets.UTF_8)).toString()
    fun groupId(profile: String, collection: String, language: StoryLanguage) = stableId("queue/$profile/$collection/${language.tag}/1")
    fun isCollection(group: StoryGroup) = group.kind == GroupKind.COLLECTION && languages.any { language ->
        (collections.map { it.id } + "radio").any { group.id == groupId(group.profileId, it, language) }
    }
    fun matches(story: SavedStory): Boolean {
        if (story.source != StorySource.BUNDLED) return story.catalogId == null
        val item = stories.firstOrNull { it.id == story.catalogId } ?: return false
        if (!item.supports(story.language)) return false
        val edition = item.edition(story.language)
        return story.id == item.savedId(story.profileId, story.language) && story.title == edition.title && story.text == edition.text && !story.machineTranslated
    }
    fun eligible(story: SavedStory, profile: ChildProfile) = matches(story) &&
        (story.source != StorySource.BUNDLED || stories.first { it.id == story.catalogId }.available(profile, story.language))

    fun save(library: FamilyLibrary, profileId: String, ids: List<String>, language: StoryLanguage): FamilyLibrary {
        require(language in languages && ids.isNotEmpty() && ids.distinct().size == ids.size)
        val profile = library.profiles.first { it.id == profileId }
        var next = library
        ids.forEach { id ->
            val item = story(id)
            require(item.available(profile, language)) { "Choose an available language and stories for this profile's youngest age." }
            val edition = item.edition(language)
            val savedId = item.savedId(profileId, language)
            val existing = next.stories.firstOrNull { it.id == savedId }
            require(existing == null || matches(existing)) { "This saved edition differs from the bundled story. Your copy has been preserved." }
            val issue = PublicationPolicy.issue(edition.title, edition.text, StorySource.BUNDLED, true, profile, language)
            require(issue == null) { issue ?: "This edition isn't available." }
            if (existing == null) next = next.copy(stories = next.stories + SavedStory(id = savedId, profileId = profileId,
                title = edition.title, text = edition.text, approved = true, source = StorySource.BUNDLED, language = language, catalogId = id))
            // An age edit can hold a copy back. Re-screen and increment before making it playable again.
            else if (!existing.approved) next = next.copy(stories = next.stories.map { if (it.id == savedId)
                it.copy(approved = true, complete = true, revision = it.revision + 1, position = 0) else it })
        }
        return next.checked()
    }
    fun saveCollection(library: FamilyLibrary, profile: String, collectionId: String, language: StoryLanguage): FamilyLibrary {
        val child = library.profiles.first { it.id == profile }
        val ids = (if (collectionId == "radio") featuredStories.filter { it.available(child, language) }.map { it.id }
            else available(collection(collectionId), child, language).map { it.id }).take(64)
        val next = save(library, profile, ids, language)
        val groupId = groupId(profile, collectionId, language)
        val old = next.groups.firstOrNull { it.id == groupId }
        val entries = ids.map { StoryEntry(stableId("entry/$groupId/$it"), story(it).savedId(profile, language)) }
        val allIds = if (collectionId == "radio") (featuredStories + stories).distinctBy { it.id }.map { it.id } else collection(collectionId).storyIds
        val canonical = allIds.map { StoryEntry(stableId("entry/$groupId/$it"), story(it).savedId(profile, language)) }
        val title = old?.title ?: if (collectionId == "radio") "Story Radio · ${language.label}" else "${collection(collectionId).title} · ${language.label}"
        require(old == null || (old.profileId == profile && old.kind == GroupKind.COLLECTION && old.title == title &&
            old.entries == canonical.filter { it in old.entries })) {
            "This saved collection differs from the included edition. Your copy is preserved. Remove its saved collection before saving the included order again; its stories stay on your shelf."
        }
        val group = StoryGroup(groupId, profile, title,
            GroupKind.COLLECTION, entries, old?.readingEntry?.takeIf { entry -> entries.any { it.id == entry } })
        return next.copy(groups = next.groups.filterNot { it.id == groupId } + group).checked()
    }
}
