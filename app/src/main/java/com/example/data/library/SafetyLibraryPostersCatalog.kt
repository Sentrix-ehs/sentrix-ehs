package com.example.data.library

object SafetyLibraryPostersCatalog {

    const val SRC_HANDBOOK = "Safety Handbook"
    const val SRC_PASSPORT = "Site Safety Passport"

    val items: List<SafetyLibraryItem> = listOf(
        SafetyLibraryItem(
            id = "bundled_poster_ehs_policy",
            category = SafetyLibraryCategory.GENERAL_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "All Site Activities",
            titleEn = "EHS Policy & Safety Stand",
            titleHi = "ईएचएस नीति एवं सुरक्षा संकल्प",
            shortDescriptionEn = "Core management commitment to an incident- and injury-free workplace with worker participation, legal compliance, and environmental protection.",
            shortDescriptionHi = "दुर्घटना और चोट मुक्त कार्यस्थल, वैधानिक अनुपालन और पर्यावरण संरक्षण के प्रति प्रबंधन की प्रतिबद्धता।",
            safetyMessageEn = "Everyone returns home, safe and well every day — THINK SAFETY and WORK SAFELY.",
            safetyMessageHi = "हर कोई हर दिन सुरक्षित और स्वस्थ घर लौटे — सुरक्षा सोचें और सुरक्षित काम करें।",
            sourceDocument = SRC_HANDBOOK,
            sourcePages = "Pages 2–4, 30",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Non-compliance with site safety procedures", "Unreported unsafe acts, near misses, and injuries", "Lack of induction or hazard awareness among new workers"),
                hazardsHi = listOf("साइट सुरक्षा नियमों का उल्लंघन", "असुरक्षित कार्य और नियर मिस की रिपोर्ट न करना", "नए श्रमिकों में सुरक्षा जागरूकता की कमी"),
                preventiveControlsEn = listOf(
                    "Observe all EHS requirements and report non-compliance immediately",
                    "Wear required PPE on site and maintain hand tools under your charge",
                    "Attend EHS induction, training, and daily Toolbox Talks",
                    "Report all injuries, near misses, and accidents to Safety Officer & Project Manager",
                    "Set a personal example in safety leadership and Ask when in Doubt"
                ),
                preventiveControlsHi = listOf(
                    "सभी ईएचएस नियमों का पालन करें और उल्लंघन की तुरंत सूचना दें",
                    "साइट पर अनिवार्य पीपीई पहनें और उपकरणों को सुरक्षित स्थिति में रखें",
                    "ईएचएस इंडक्शन, प्रशिक्षण और टूलबॉक्स टॉक में भाग लें",
                    "किसी भी चोट, नियर मिस या दुर्घटना की तुरंत रिपोर्ट करें",
                    "संदेह होने पर हमेशा पूछें और सुरक्षित कार्य नेतृत्व दिखाएं"
                ),
                dosEn = listOf("Listen carefully to Safety Induction before work", "Verify valid Permit to Work & JSA", "Start Safe, Work Safe, Finish Safe"),
                dosHi = listOf("कार्य से पहले सेफ्टी इंडक्शन ध्यान से सुनें", "वैध वर्क परमिट और जेएसए की पुष्टि करें", "सुरक्षित शुरुआत करें, सुरक्षित काम करें, सुरक्षित समाप्त करें"),
                dontsEn = listOf("Do not use mobile phones while walking or working", "Do not bring matches, cigarettes, alcohol, or uncertified tools to site", "Do not work without adequate PPE"),
                dontsHi = listOf("चलते या काम करते समय मोबाइल फोन का उपयोग न करें", "साइट पर माचिस, सिगरेट, शराब या गैर-प्रमाणित उपकरण न लाएं", "पर्याप्त पीपीई के बिना कोई कार्य न करें"),
                requiredPpeEn = listOf("Safety Helmet", "Reflective Vest", "Steel-Toe Safety Shoes", "Safety Glasses"),
                requiredPpeHi = listOf("सेफ्टी हेलमेट", "रिफ्लेक्टिव जैकेट", "स्टील-टो सेफ्टी शूज", "सेफ्टी ग्लासेस")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_no_smoking_mobile",
            category = SafetyLibraryCategory.GENERAL_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Site Discipline & Access",
            titleEn = "Zero Tolerance: No Smoking, Alcohol, Tobacco & Unsafe Mobile Use",
            titleHi = "धूम्रपान, गुटखा, शराब और चलते समय मोबाइल पर पूर्ण प्रतिबंध",
            shortDescriptionEn = "Strict site prohibition on smoking, gutkha/spitting, alcohol/illicit drugs, and walking or operating machinery while using mobile phones.",
            shortDescriptionHi = "साइट पर धूम्रपान, गुटखा/थूकना, शराब/नशीले पदार्थ और काम या चलते समय मोबाइल फोन के उपयोग पर सख्त रोक।",
            safetyMessageEn = "Stand at a safe location to answer calls — working at height or operating machinery on a phone is strictly prohibited.",
            safetyMessageHi = "कॉल उठाने के लिए सुरक्षित स्थान पर खड़े हों — ऊंचाई या मशीन पर फोन का उपयोग सख्त वर्जित है।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 5–6; Passport p. 2",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Fire ignition from matches or cigarettes", "Impaired judgment from alcohol or drugs", "Trips, falls, and struck-by incidents while distracted on mobile phones"),
                hazardsHi = listOf("माचिस या सिगरेट से आग लगने का खतरा", "शराब या नशे से निर्णय क्षमता में कमी", "मोबाइल फोन पर ध्यान भटकने से फिसलने व गिरने का खतरा"),
                preventiveControlsEn = listOf("Zero smoking on site at all times", "No chewing gutkha/tobacco or spitting on site", "Anyone under alcohol/drug influence is removed immediately and permanently barred", "Stop walking and move to a safe zone before answering any call"),
                preventiveControlsHi = listOf("साइट पर हर समय धूम्रपान निषेध", "गुटखा/तंबाकू चबाना और थूकना सख्त मना है", "शराब या नशे की हालत में पाए जाने पर साइट से स्थायी निष्कासन", "कॉल लेने से पहले सुरक्षित स्थान पर रुकें"),
                dosEn = listOf("Use designated pedestrian walkways", "Stand in a safe zone to take urgent calls", "Report intoxicated persons immediately"),
                dosHi = listOf("निर्धारित पैदल मार्ग का उपयोग करें", "आवश्यक कॉल के लिए सुरक्षित स्थान पर खड़े हों", "नशे में व्यक्ति की तुरंत सूचना दें"),
                dontsEn = listOf("Never walk while talking or texting on phone", "Never carry matches, cigarettes, or cameras into hazardous zones", "Never operate machinery or work at height during calls"),
                dontsHi = listOf("मोबाइल देखते या बात करते हुए न चलें", "खतरनाक क्षेत्र में माचिस, सिगरेट या कैमरा न ले जाएं", "मशीन चलाते या ऊंचाई पर कॉल न करें"),
                requiredPpeEn = listOf("Mandatory Site PPE"),
                requiredPpeHi = listOf("अनिवार्य साइट पीपीई")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_ptw_workflow",
            category = SafetyLibraryCategory.GENERAL_SAFETY,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Permit to Work (PTW)",
            titleEn = "Permit to Work (PTW) Six-Step Lifecycle",
            titleHi = "परमिट टू वर्क (PTW) कार्य-प्रणाली",
            shortDescriptionEn = "Written authorization workflow controlling non-routine and hazardous work from Intent to Work and JSA/HIRA through permit closure.",
            shortDescriptionHi = "नॉन-रूटीन और जोखिम भरे कार्यों के लिए जेएसए/हीरा से लेकर परमिट बंद करने तक की लिखित अनुमति प्रक्रिया।",
            safetyMessageEn = "No PTW = No Work. If discrepancies are found, the permit is revoked immediately until rectified.",
            safetyMessageHi = "बिना वैध वर्क परमिट के कोई कार्य नहीं — विसंगति मिलने पर परमिट तुरंत रद्द होगा।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook p. 7; Passport pp. 12–13",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Unauthorized simultaneous work (SIMOPS)", "Unidentified task hazards without JSA/HIRA", "Unclosed permits leaving equipment unsafe"),
                hazardsHi = listOf("अनधिकृत और एक साथ कई कार्य (SIMOPS)", "जेएसए/हीरा के बिना अज्ञात खतरे", "अधूरे बंद परमिट से असुरक्षित स्थिति"),
                preventiveControlsEn = listOf(
                    "Follow 6 steps: Intent to Work -> JSA/MOS -> PTW Application -> JSA Briefing -> Work in Progress -> Close Permit",
                    "Attach specific checklists (WAH, Hot Work, Confined Space), HIRA, and Last Minute Risk Assessment",
                    "Only authorized personnel who cleared PTW assessment may issue or receive permits"
                ),
                preventiveControlsHi = listOf(
                    "6 चरण अपनाएं: कार्य योजना -> जेएसए/एमओएस -> परमिट आवेदन -> जेएसए ब्रीफिंग -> सुरक्षित कार्य -> परमिट समापन",
                    "विशिष्ट चेकलिस्ट, हीरा (HIRA) और लास्ट मिनट रिस्क असेसमेंट संलग्न करें",
                    "केवल प्रशिक्षित और अधिकृत कर्मी ही परमिट जारी या प्राप्त करें"
                ),
                dosEn = listOf("Display approved PTW & JSA at workplace", "Brief entire crew on JSA before starting", "Sign off and close permit after housekeeping"),
                dosHi = listOf("स्वीकृत परमिट और जेएसए कार्यस्थल पर रखें", "काम से पहले पूरी टीम को जेएसए समझाएं", "सफाई के बाद परमिट विधिवत बंद करें"),
                dontsEn = listOf("Never start work without a valid signed PTW", "Never exceed permit time, location, or scope", "Never hand over permit to untrained personnel"),
                dontsHi = listOf("वैध हस्ताक्षरित परमिट के बिना काम न करें", "परमिट के समय, स्थान या दायरे से बाहर काम न करें", "अप्रशिक्षित व्यक्ति को परमिट न सौंपें"),
                requiredPpeEn = listOf("Task-Specific PPE as listed on PTW"),
                requiredPpeHi = listOf("परमिट में निर्दिष्ट कार्य-आधारित पीपीई")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_workmen_grading",
            category = SafetyLibraryCategory.GENERAL_SAFETY,
            contentType = LibraryContentType.INSTRUCTION,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Workforce Deployment & Supervision",
            titleEn = "Workmen Grading Policy (Level 1 / 2 / 3) & Supervision Rule",
            titleHi = "श्रमिक ग्रेडिंग नीति (लेवल 1 / 2 / 3) और पर्यवेक्षण नियम",
            shortDescriptionEn = "Color-coded helmet sticker grading based on experience and risk zones, age eligibility, and mandatory close supervision.",
            shortDescriptionHi = "अनुभव, कौशल और जोखिम क्षेत्र के आधार पर रंग-कोडित हेलमेट स्टिकर ग्रेडिंग तथा अनिवार्य पर्यवेक्षण नियम।",
            safetyMessageEn = "NO SUPERVISION — NO WORK. Always verify worker skill level before assigning high-risk tasks.",
            safetyMessageHi = "बिना पर्यवेक्षण — कोई कार्य नहीं। उच्च जोखिम कार्य से पहले श्रमिक ग्रेड की जांच करें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Page 10",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Assigning inexperienced workers to High-Risk tasks", "Child/adolescent employment (<18 yrs)", "Unsupervised field work"),
                hazardsHi = listOf("कम अनुभवी श्रमिकों को उच्च जोखिम कार्य में लगाना", "18 वर्ष से कम आयु के व्यक्तियों का कार्य", "बिना पर्यवेक्षण के साइट कार्य"),
                preventiveControlsEn = listOf(
                    "Children and adolescents (<18 yrs) are strictly prohibited",
                    "Only medically fit adults (18 to 58 yrs) permitted; >50 yrs excluded from critical ops (WAH, Deep Excavation, >4G welding)",
                    "Level-1 (Red, <1 yr exp): Low-Risk areas only; Level-2 (Yellow, 1–5 yrs): Low & Medium Risk; Level-3 (Green, >5 yrs): All risk zones",
                    "Indicate grading via 25 mm color-coded sticker on safety helmet and ID card"
                ),
                preventiveControlsHi = listOf(
                    "18 वर्ष से कम आयु के बच्चों व किशोरों का कार्य पूर्णतः प्रतिबंधित",
                    "केवल 18 से 58 वर्ष के स्वस्थ वयस्कों को अनुमति; 50+ आयु वालों को अत्यधिक जोखिम कार्य से दूर रखें",
                    "लेवल-1 (लाल, <1 वर्ष): केवल निम्न जोखिम; लेवल-2 (पीला, 1–5 वर्ष): निम्न व मध्यम; लेवल-3 (हरा, >5 वर्ष): सभी क्षेत्र",
                    "सुरक्षा हेलमेट और आईडी कार्ड पर 25 मिमी रंग-कोडित स्टिकर लगाएं"
                ),
                dosEn = listOf("Verify induction and job-specific training before deployment", "Maintain close competent supervision at all times"),
                dosHi = listOf("तैनाती से पहले इंडक्शन और जॉब-स्पेसिफिक प्रशिक्षण जांचें", "हर समय सक्षम पर्यवेक्षण बनाए रखें"),
                dontsEn = listOf("Never allow Level-1 (Red) workers in Medium/High risk zones", "Never permit work without a nominated supervisor"),
                dontsHi = listOf("लेवल-1 (लाल) श्रमिकों को मध्यम/उच्च जोखिम क्षेत्र में न भेजें", "नामित सुपरवाइजर के बिना काम न करें")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_life_saving_rules",
            category = SafetyLibraryCategory.LIFE_SAVING_RULES,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "All Critical Risk Work",
            titleEn = "10 Life-Saving Golden Rules & Top 10 Killer Risks",
            titleHi = "10 जीवन रक्षक गोल्डन नियम एवं शीर्ष 10 घातक खतरे",
            shortDescriptionEn = "Ten non-negotiable Life-Saving Rules and the Top 10 Killer Risks that every employee and contractor must respect to stay alive.",
            shortDescriptionHi = "दस अनिवार्य जीवन रक्षक नियम और शीर्ष 10 घातक जोखिम जिनका पालन जीवित रहने के लिए आवश्यक है।",
            safetyMessageEn = "Respect the 10 Life-Saving Rules every single shift — zero compromise on life safety.",
            safetyMessageHi = "जीवित रहने के लिए 10 जीवन रक्षक गोल्डन नियमों का हर शिफ्ट में सम्मान करें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 3, 6",
            details = SafetyLibraryDetails(
                hazardsEn = listOf(
                    "Top 10 Killer Risks: 1) Moving Machinery, 2) Vehicles, 3) Fall From Height, 4) Mobile Equipment, 5) Collapsing Structures",
                    "6) Suspended Load, 7) Electricity, 8) Toxic Gas / Asphyxiation, 9) Toxic Metal / Burns, 10) Deep Excavation"
                ),
                hazardsHi = listOf(
                    "शीर्ष 10 घातक खतरे: 1) चलती मशीनरी, 2) वाहन, 3) ऊंचाई से गिरना, 4) मोबाइल उपकरण, 5) संरचना ढहना",
                    "6) लटकता भार, 7) बिजली, 8) जहरीली गैस / दम घुटना, 9) जहरीली धातु / जलना, 10) गहरी खुदाई"
                ),
                preventiveControlsEn = listOf(
                    "1. Work Authorization: Work only with a valid Work Permit and in Fit & Able condition",
                    "2. Work at Height: 100% tie-off and fall protection when fall risk is beyond 1.8 m",
                    "3. Line of Fire: Keep yourself out of the line of fire of moving vehicles/loads",
                    "4. Lifting: Respect load handling rules and never stand under a suspended load",
                    "5. Excavation: Protect excavation and trench walls before entry",
                    "6. Energy Isolation: Verify LOTO isolation and zero energy before starting work",
                    "7. Machine & Powered Tools: Prevent exposure to dangerous parts; respect electrical clearance",
                    "8. Confined Space: Follow confined space entry, gas testing, and toxic gas rules",
                    "9. Hot Work: Control all flammable materials and ignition sources; never disable safety devices",
                    "10. Expected Safe Behaviour: Follow all H&S rules, traffic laws, signals, and wear required PPE"
                ),
                preventiveControlsHi = listOf(
                    "1. कार्य अनुमति: केवल वैध वर्क परमिट और स्वस्थ स्थिति में कार्य करें",
                    "2. ऊंचाई पर कार्य: 1.8 मीटर से अधिक ऊंचाई पर 100% टाई-ऑफ अनिवार्य",
                    "3. लाइन ऑफ फायर: चलती मशीनरी, वाहन व भार की सीध से दूर रहें",
                    "4. लिफ्टिंग: लटके हुए भार के नीचे कभी न खड़े हों",
                    "5. खुदाई: खुदाई व ट्रेंच के लिए उचित ढलान/सुरक्षा दें",
                    "6. एनर्जी आइसोलेशन: LOTO और शून्य ऊर्जा सुनिश्चित करें",
                    "7. मशीन व पावर टूल्स: खतरनाक पुर्जों व बिजली से दूरी रखें",
                    "8. सीमित स्थान: परमिट, गैस जांच और सुरक्षित प्रक्रिया का पालन करें",
                    "9. हॉट वर्क: ज्वलनशील पदार्थ व चिंगारी पर नियंत्रण रखें",
                    "10. सुरक्षित व्यवहार: यातायात, सुरक्षा नियम और अनिवार्य पीपीई का पालन करें"
                ),
                dosEn = listOf("Verify all Life-Saving controls before starting critical work", "Intervene immediately if any Golden Rule is at risk"),
                dosHi = listOf("किसी भी जोखिम कार्य से पहले सभी जीवन रक्षक नियंत्रण जांचें", "नियम टूटते दिखने पर तुरंत कार्य रोकें"),
                dontsEn = listOf("Never bypass guards, interlocks, or safety devices", "Never walk under suspended loads or work unanchored at height"),
                dontsHi = listOf("कभी किसी सुरक्षा उपकरण या गार्ड को निष्क्रिय न करें", "लटके भार के नीचे न चलें और ऊंचाई पर बिना हुक काम न करें"),
                requiredPpeEn = listOf("Full Site Mandatory PPE + Task-Specific Critical PPE"),
                requiredPpeHi = listOf("संपूर्ण अनिवार्य साइट पीपीई + कार्य-आधारित पीपीई")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_mandatory_ppe",
            category = SafetyLibraryCategory.PPE_AWARENESS,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "All Site Work",
            titleEn = "Mandatory & Job-Specific PPE Matrix",
            titleHi = "अनिवार्य एवं कार्य-आधारित व्यक्तिगत सुरक्षा उपकरण (PPE)",
            shortDescriptionEn = "Baseline mandatory PPE required to enter site plus body-part and task-specific protection for welding, grinding, drilling, and noisy tasks.",
            shortDescriptionHi = "साइट पर अनिवार्य बेसिक पीपीई तथा वेल्डिंग, ग्राइंडिंग, ड्रिलिंग व शोर वाले कार्यों के लिए विशिष्ट पीपीई चार्ट।",
            safetyMessageEn = "Wear the right PPE properly every time — replace defective or damaged PPE immediately.",
            safetyMessageHi = "हर बार सही पीपीई ठीक से पहनें — खराब या टूटे पीपीई को तुरंत बदलें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 10–11; Passport p. 9",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Head injury from falling objects", "Eye/face injury from flying sparks or dust", "Foot crushing or puncture", "Noise-induced hearing loss"),
                hazardsHi = listOf("गिरती वस्तुओं से सिर की चोट", "चिंगारी या धूल से आंख/चेहरे की चोट", "पैर दबने या छिदने का खतरा", "अधिक शोर से श्रवण क्षति"),
                preventiveControlsEn = listOf(
                    "Mandatory Basic PPE: Safety Helmet with chin strap fastened, High-Vis Reflective Vest, Steel-Toe Shoes, Safety Glasses & Gloves",
                    "Eye/Face: Safety goggles or face shield (grinding/cutting); Welding helmet for hot work",
                    "Hearing: Earplugs or earmuffs for noisy activities > 85 dBA",
                    "Full-body harness and specialized PPE must be inspected before every shift"
                ),
                preventiveControlsHi = listOf(
                    "अनिवार्य पीपीई: चिन स्ट्रैप बंधा हेलमेट, हाई-विजिबिलिटी जैकेट, स्टील-टो जूते, सेफ्टी चश्मा और दस्ताने",
                    "आंख/चेहरा: सेफ्टी चश्मा, फेस शील्ड (ग्राइंडिंग) और वेल्डिंग शील्ड",
                    "श्रवण सुरक्षा: शोर वाले कार्य में ईयरप्लग या ईयरमफ",
                    "फुल बॉडी हार्नेस और विशेष पीपीई की प्रतिदिन जांच करें"
                ),
                dosEn = listOf("Fasten helmet chin strap securely", "Keep all PPE clean and in good working condition"),
                dosHi = listOf("हेलमेट की चिन स्ट्रैप मजबूती से बांधें", "सभी पीपीई साफ और सही स्थिति में रखें"),
                dontsEn = listOf("Never enter site without helmet, vest, and safety shoes", "Never use cracked helmets or torn gloves"),
                dontsHi = listOf("हेलमेट, जैकेट और सेफ्टी शूज के बिना साइट में प्रवेश न करें", "टूटे हेलमेट या फटे दस्ताने उपयोग न करें"),
                requiredPpeEn = listOf("Helmet w/ Chin Strap", "Reflective Vest", "Steel-Toe Shoes", "Safety Glasses", "Task Gloves", "Face Shield / Earplugs"),
                requiredPpeHi = listOf("चिन स्ट्रैप हेलमेट", "रिफ्लेक्टिव जैकेट", "स्टील-टो जूते", "सेफ्टी ग्लासेस", "दस्ताने", "फेस शील्ड / ईयरप्लग")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_gloves_matrix",
            category = SafetyLibraryCategory.PPE_AWARENESS,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Hand Protection Selection",
            titleEn = "Safety Hand Gloves Selection Matrix (7 Industrial Types)",
            titleHi = "सुरक्षा दस्ताने चयन चार्ट (7 औद्योगिक प्रकार)",
            shortDescriptionEn = "Task-by-task glove selection matrix matching chemical, rigging, cut-resistant, welding, electrical, and glass/sheet handling hazards.",
            shortDescriptionHi = "रासायनिक, रिगिंग, कट-रेसिस्टेंट, वेल्डिंग, विद्युत और शीट मेटल कार्य के लिए सही दस्ताने चुनने का चार्ट।",
            safetyMessageEn = "Your hands are your best tools — match the glove material to the exact hazard.",
            safetyMessageHi = "आपके हाथ अमूल्य हैं — कार्य के खतरे के अनुसार सही सुरक्षा दस्ताने पहनें।",
            sourceDocument = SRC_HANDBOOK,
            sourcePages = "Page 12",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Chemical burns from acids, caustics, and solvents", "Cuts from sharp edges, glass, or rebar", "Thermal burns during welding", "High-voltage electrical shock"),
                hazardsHi = listOf("एसिड, सॉल्वेंट से रासायनिक जलन", "तेज धार, कांच या सरिया से कटने का खतरा", "वेल्डिंग में ताप से जलना", "हाई-वोल्टेज विद्युत झटका"),
                preventiveControlsEn = listOf(
                    "1. PVC & Rubber Gloves: Acids, solvents, alcohol, refueling oils, spill cleanup, concrete mixing",
                    "2. Neoprene & Nitrile Gloves: Caustics, acids, solvents, detergents & cleaning agents",
                    "3. Cotton Gloves: Holding handrails while climbing ladders",
                    "4. High Cut-Resistant Latex-Coated Gloves: Material handling, scaffold erection, rebar, pipe cutting, sharp edges",
                    "5. Welders Leather Gloves: High heat, hot work, welding & rigging",
                    "6. Heavy Rubber Electrical Gloves: High-voltage electrical works",
                    "7. NDJ S2 Gloves: Bricks, glass handling, and sheet metal work"
                ),
                preventiveControlsHi = listOf(
                    "1. पीवीसी एवं रबर दस्ताने: एसिड, सॉल्वेंट, तेल रिफ्यूलिंग, स्पिल सफाई, कंक्रीट कार्य",
                    "2. नियोप्रीन एवं नाइट्राइल दस्ताने: कॉस्टिक, एसिड, डिटर्जेंट और सफाई रसायन",
                    "3. कॉटन दस्ताने: सीढ़ी चढ़ते समय रेलिंग पकड़ने हेतु",
                    "4. हाई कट-रेसिस्टेंट दस्ताने: मटेरियल हैंडलिंग, मचान, सरिया, पाइप कटिंग",
                    "5. वेल्डर चमड़े के दस्ताने: उच्च ताप, हॉट वर्क, वेल्डिंग व रिगिंग",
                    "6. हेवी रबर इलेक्ट्रिकल दस्ताने: हाई-वोल्टेज विद्युत कार्य",
                    "7. NDJ S2 दस्ताने: ईंट, कांच और शीट मेटल कार्य"
                ),
                dosEn = listOf("Inspect gloves for pinholes or tears before wear", "Use dielectric-tested rubber gloves for electrical work"),
                dosHi = listOf("पहनने से पहले दस्तानों में छेद या फटाव जांचें", "विद्युत कार्य में प्रमाणित रबर दस्ताने पहनें"),
                dontsEn = listOf("Never handle chemicals with cotton or bare hands", "Never wear loose gloves near rotating machinery"),
                dontsHi = listOf("रसायनों को खाली हाथ या कॉटन दस्ताने से न छुएं", "घूमती मशीनों के पास ढीले दस्ताने न पहनें"),
                requiredPpeEn = listOf("Task-Matched Certified Hand Gloves"),
                requiredPpeHi = listOf("कार्य-आधारित प्रमाणित सुरक्षा दस्ताने")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_work_at_height",
            category = SafetyLibraryCategory.WORKING_AT_HEIGHT,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Work at Height",
            titleEn = "Working at Height & 6-Step Full-Body Harness Safety",
            titleHi = "ऊंचाई पर कार्य एवं फुल-बॉडी सेफ्टी हार्नेस सुरक्षा",
            shortDescriptionEn = "100% fall protection controls, double lanyard with shock absorber & auto-lock carabiner, overhead anchorage, edge barricading, and 6-step harness donning.",
            shortDescriptionHi = "ऊंचाई पर 100% फॉल प्रोटेक्शन, डबल लैनयार्ड व शॉक एब्जॉर्बर हार्नेस, सिर के ऊपर एंकरेज और सही पहनने की विधि।",
            safetyMessageEn = "100% Tie-Off above 1.8 m — Anchor above head level and keep tools tethered away from edges.",
            safetyMessageHi = "1.8 मीटर से ऊपर 100% टाई-ऑफ — सिर के ऊपर एंकर करें और औजारों को किनारे से दूर बांधकर रखें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 9, 13–14; Passport pp. 18–19",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Fatal fall from unprotected edges, roofs, or cutouts", "Dropped tools/materials striking workers below", "Harness failure from improper fit or worn webbing"),
                hazardsHi = listOf("खुले किनारों, छत या कटआउट से गिरावट", "ऊपर से औजार या सामग्री गिरने से नीचे के श्रमिकों को चोट", "गलत तरीके से पहने या खराब हार्नेस की विफलता"),
                preventiveControlsEn = listOf(
                    "Use full-body safety harness with double lanyard, shock absorber & auto-lock carabiner at >= 1.8 m",
                    "6-Step Donning: 1) Shake out harness, 2) Undo buckles, 3) Don & adjust shoulder straps, 4) Connect leg straps, 5) Connect chest strap, 6) Final snug fit",
                    "Anchor lanyard to a rigid point above head level or approved lifeline",
                    "Cover and hard-barricade all floor/ceiling openings & cutouts with toe boards and safety nets",
                    "Tether all hand tools with tool lanyards; never place loose tools near edges"
                ),
                preventiveControlsHi = listOf(
                    "1.8 मीटर या अधिक ऊंचाई पर डबल लैनयार्ड, शॉक एब्जॉर्बर वाला फुल-बॉडी हार्नेस पहनें",
                    "6 चरण: 1) झाड़कर जांचें, 2) बकल खोलें, 3) कंधे पर पहनें, 4) लेग स्ट्रैप जोड़ें, 5) चेस्ट स्ट्रैप बांधें, 6) पट्टियां कसें",
                    "हार्नेस को हमेशा सिर के ऊपर मजबूत एंकर पॉइंट या लाइफलाइन से हुक करें",
                    "सभी फ्लोर/सीलिंग कटआउट को मजबूत कवर, टो-बोर्ड और सेफ्टी नेट से सुरक्षित करें",
                    "सभी हैंड टूल्स को टूल लैनयार्ड से बांधकर रखें"
                ),
                dosEn = listOf("Inspect harness stitching, buckles & hooks before wear", "Maintain handrails, toe boards & rigid platforms"),
                dosHi = listOf("पहनने से पहले हार्नेस की सिलाई व हुक जांचें", "हैंडरेल, टो-बोर्ड और स्थिर प्लेटफॉर्म उपयोग करें"),
                dontsEn = listOf("Never leave floor or ceiling openings uncovered", "Never climb or work without 100% double-lanyard tie-off"),
                dontsHi = listOf("फर्श या छत के खुले कटआउट को असुरक्षित न छोड़ें", "बिना 100% टाई-ऑफ के ऊंचाई पर कार्य न करें"),
                requiredPpeEn = listOf("Full-Body Double-Lanyard Harness", "Helmet w/ Chin Strap", "Tool Lanyards", "Safety Shoes", "Cut-Resistant Gloves"),
                requiredPpeHi = listOf("डबल लैनयार्ड फुल-बॉडी हार्नेस", "चिन स्ट्रैप हेलमेट", "टूल लैनयार्ड", "सेफ्टी शूज", "कट-रेसिस्टेंट दस्ताने")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_openings_dropped",
            category = SafetyLibraryCategory.WORKING_AT_HEIGHT,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Edge Protection & Dropped Objects",
            titleEn = "Openings, Cutouts & Dropped Object Prevention",
            titleHi = "कटआउट/ओपनिंग सुरक्षा एवं गिरती वस्तुओं से बचाव",
            shortDescriptionEn = "Hard barricading for openings and excavations, lifeline anchoring near edges, safety nets, and hand tool tethering.",
            shortDescriptionHi = "खुले गड्ढों और कटआउट की हार्ड बैरिकेडिंग, किनारों पर लाइफलाइन एंकरेज, सेफ्टी नेट और टूल लैनयार्ड सुरक्षा।",
            safetyMessageEn = "Cover every hole, barricade every edge, and tether every tool at height.",
            safetyMessageHi = "हर खुला गड्ढा ढकें, हर किनारा बैरिकेड करें और हर औजार बांधकर रखें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 8–9, 14; Passport pp. 19, 22–23",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Stepping into unprotected floor or shaft cutouts", "Falling nuts, spanners, or scrap hitting workers below"),
                hazardsHi = listOf("खुले फर्श या शाफ्ट कटआउट में गिरना", "ऊपर से नट, स्पैनर या मलबा नीचे गिरना"),
                preventiveControlsEn = listOf("Cover openings securely and erect hard barricading with warning signs", "Install adequate-strength safety nets beneath elevated work", "Anchor hand tools using certified tool lanyards and keep tools in a closed toolbox"),
                preventiveControlsHi = listOf("ओपनिंग को मजबूती से ढकें और हार्ड बैरिकेडिंग लगाएं", "ऊंचाई के काम के नीचे मजबूत सेफ्टी नेट लगाएं", "हैंड टूल्स को टूल लैनयार्ड से बांधें और टूलबॉक्स में रखें"),
                dosEn = listOf("Report any uncovered hole immediately to supervisor", "Barricade drop zone beneath overhead work"),
                dosHi = listOf("किसी भी खुले गड्ढे की तुरंत सूचना दें", "ऊपरी कार्य के नीचे ड्रॉप जोन बैरिकेड करें"),
                dontsEn = listOf("Never remove covers or toe boards without authorization", "Never throw tools or materials down from height"),
                dontsHi = listOf("बिना अनुमति कवर या टो-बोर्ड न हटाएं", "ऊंचाई से कभी औजार या सामग्री नीचे न फेंकें"),
                requiredPpeEn = listOf("Helmet w/ Chin Strap", "Full-Body Harness", "Tool Lanyards", "Safety Shoes"),
                requiredPpeHi = listOf("चिन स्ट्रैप हेलमेट", "फुल-बॉडी हार्नेस", "टूल लैनयार्ड", "सेफ्टी शूज")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_scaffold_ladder",
            category = SafetyLibraryCategory.SCAFFOLDING_LADDER,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Scaffolding & Ladder Access",
            titleEn = "Scaffolding, Scafftag & Safe Ladder Access Poster",
            titleHi = "मचान (स्कैफोल्ड), स्कैफ-टैग एवं सुरक्षित सीढ़ी उपयोग पोस्टर",
            shortDescriptionEn = "Qualified scaffold erection, Red/Green Scafftag rules, mobile wheel locks, 3-plank bridge walkways, and ladder 3 m / top-3-rung limits.",
            shortDescriptionHi = "योग्य स्कैफोल्डर द्वारा मचान निर्माण, लाल/हरा स्कैफ-टैग, मोबाइल व्हील लॉक, 3-प्लैंक ब्रिज और सीढ़ी के नियम।",
            safetyMessageEn = "Check the Green Scafftag before climbing — never push a mobile scaffold with anyone on it.",
            safetyMessageHi = "चढ़ने से पहले हरा स्कैफ-टैग जांचें — किसी के खड़े होने पर मोबाइल मचान कभी न धकेलें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 15–16; Passport pp. 14–15, 20–21",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Scaffold collapse or toppling of unlocked mobile towers", "Falls from incomplete guardrails or uninspected scaffolds", "Ladder slipping or overreaching on top 3 rungs"),
                hazardsHi = listOf("असुरक्षित मचान ढहना या अनलॉक मोबाइल टावर पलटना", "अधूरी रेलिंग या बिना निरीक्षण मचान से गिरना", "सीढ़ी फिसलना या ऊपरी 3 पायदानों पर काम करना"),
                preventiveControlsEn = listOf(
                    "Scaffolds erected/dismantled only by qualified scaffolders and inspected by Safety Officer",
                    "Scafftag system: RED tag = DO NOT USE; GREEN tag = Safe for use",
                    "Full guarding: top handrail, mid-rail, toe board, sole board, base plates, and diagonal bracing",
                    "Lock mobile scaffold wheels when stationary; anchor harness to a rigid external point where possible",
                    "Ladders: max 3 m vertical length, helper holds base, never work on top 3 rungs; stop scaffold work in high winds"
                ),
                preventiveControlsHi = listOf(
                    "मचान का निर्माण केवल योग्य स्कैफोल्डर द्वारा और सेफ्टी ऑफिसर के निरीक्षण में हो",
                    "स्कैफ-टैग नियम: लाल टैग = उपयोग वर्जित; हरा टैग = सुरक्षित",
                    "टॉप रेल, मिड-रेल, टो-बोर्ड, बेस प्लेट और ब्रेसिंग अनिवार्य",
                    "मोबाइल मचान के पहिए लॉक करें और तेज हवा में कार्य बंद करें",
                    "सीढ़ी अधिकतम 3 मीटर, नीचे सहकर्मी पकड़े, अंतिम 3 पायदानों पर काम न करें"
                ),
                dosEn = listOf("Check Green Scafftag date & signature daily", "Lock all 4 mobile tower casters before ascending"),
                dosHi = listOf("प्रतिदिन हरा स्कैफ-टैग जांचें", "चढ़ने से पहले सभी पहिए लॉक करें"),
                dontsEn = listOf("Never climb a Red-tagged or untagged scaffold", "Never push a mobile scaffold while someone is on it"),
                dontsHi = listOf("लाल टैग या बिना टैग मचान पर न चढ़ें", "मचान पर किसी के होने पर उसे न धकेलें"),
                requiredPpeEn = listOf("Double-Lanyard Harness", "Helmet w/ Chin Strap", "Safety Shoes", "Cut-Resistant Gloves"),
                requiredPpeHi = listOf("डबल लैनयार्ड हार्नेस", "चिन स्ट्रैप हेलमेट", "सेफ्टी शूज", "कट-रेसिस्टेंट दस्ताने")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_electrical_loto",
            category = SafetyLibraryCategory.ELECTRICAL_LOTO,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Electrical Work & LOTO",
            titleEn = "Electrical Safety, ELCB/RCD & Lockout-Tagout (LOTO)",
            titleHi = "विद्युत सुरक्षा, ELCB/RCD एवं लॉकआउट-टैगआउट (LOTO)",
            shortDescriptionEn = "Industrial sockets with ELCB/RCD, elevated insulated cable routing (>= 2.5 m), double insulation, unobstructed panels with CPR charts, and mandatory LOTO + PTW.",
            shortDescriptionHi = "ELCB/RCD युक्त औद्योगिक सॉकेट, 2.5 मीटर ऊपर इंसुलेटेड केबल रूटिंग, डबल इंसुलेशन, सीपीआर चार्ट और अनिवार्य LOTO + PTW।",
            safetyMessageEn = "Treat every circuit as LIVE until isolated, locked, tagged, and tested for zero energy.",
            safetyMessageHi = "आइसोलेशन, लॉक-टैग और शून्य ऊर्जा की पुष्टि होने तक हर सिस्टम को लाइव मानें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook p. 17; Passport pp. 32–33, 41–42",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Electrocution from damaged cords or domestic plugs", "Short circuits from cables on wet ground or sharp metal", "Unexpected energization during electrical maintenance"),
                hazardsHi = listOf("खराब तार या घरेलू प्लग से करंट का खतरा", "गीली जमीन या धातु पर केबल से शॉर्ट सर्किट", "रखरखाव के दौरान अचानक बिजली चालू होना"),
                preventiveControlsEn = listOf(
                    "Use industrial sockets protected with working 30 mA ELCB/RCD and proper grounding — NO domestic plugs",
                    "Elevate electrical cables >= 2.5 m above ground using insulated hooks/stands",
                    "Use double-insulated cables; keep electric boards unobstructed with hazard sign + CPR chart",
                    "Tag defective cords Out of Service and remove immediately; apply LOTO + PTW before any electrical maintenance"
                ),
                preventiveControlsHi = listOf(
                    "केवल ELCB/RCD और अर्थिंग वाले औद्योगिक सॉकेट उपयोग करें — घरेलू प्लग वर्जित",
                    "बिजली के तारों को इंसुलेटेड स्टैंड पर 2.5 मीटर ऊपर रखें",
                    "डबल इंसुलेटेड तार उपयोग करें और पैनल का रास्ता साफ रखें",
                    "खराब केबल पर आउट ऑफ सर्विस टैग लगाएं; रखरखाव में LOTO + PTW अनिवार्य"
                ),
                dosEn = listOf("Test ELCB/RCD regularly and verify zero energy", "Unplug tools when not in use"),
                dosHi = listOf("ELCB/RCD नियमित जांचें और शून्य ऊर्जा सत्यापित करें", "उपयोग न होने पर प्लग निकालें"),
                dontsEn = listOf("Never use domestic extension strips or taped joints", "Never block access to electrical distribution panels"),
                dontsHi = listOf("घरेलू एक्सटेंशन बोर्ड या कटे तार उपयोग न करें", "विद्युत पैनल के सामने सामान न रखें"),
                requiredPpeEn = listOf("Insulated HV Rubber Gloves", "Dielectric Safety Shoes", "Safety Helmet", "Arc Flash PPE"),
                requiredPpeHi = listOf("इंसुलेटेड रबर दस्ताने", "डाइइलेक्ट्रिक सेफ्टी शूज", "सेफ्टी हेलमेट", "आर्क फ्लैश पीपीई")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_overhead_power",
            category = SafetyLibraryCategory.ELECTRICAL_LOTO,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Work Near Overhead Lines",
            titleEn = "Overhead Power Lines, Step & Touch Potential Hazard",
            titleHi = "ओवरहेड विद्युत लाइनें, स्टेप एवं टच पोटेंशियल खतरा",
            shortDescriptionEn = "Clearance distances for cranes near overhead lines and understanding fatal fault/induced voltage, step potential, and touch potential currents.",
            shortDescriptionHi = "ओवरहेड बिजली लाइनों के पास क्रेन की सुरक्षित दूरी और स्टेप व टच पोटेंशियल करंट से बचाव।",
            safetyMessageEn = "Maintain safe clearance (minimum 10 ft / site-mandated voltage distance) from all overhead power lines.",
            safetyMessageHi = "ओवरहेड पावर लाइनों के पास काम करते समय हमेशा सुरक्षित दूरी बनाए रखें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Page 27",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Crane boom contacting or arcing to overhead conductors", "Touch potential current through body", "Step potential ground voltage gradient"),
                hazardsHi = listOf("क्रेन बूम का ओवरहेड बिजली तार से संपर्क", "टच पोटेंशियल करंट", "जमीन में स्टेप पोटेंशियल झटका"),
                preventiveControlsEn = listOf("Survey overhead lines before mobilizing cranes", "Do not operate cranes within 10 feet of overhead power lines", "Use goalposts, warning signage, and dedicated spotter"),
                preventiveControlsHi = listOf("क्रेन लगाने से पहले ओवरहेड लाइनों का सर्वेक्षण करें", "10 फीट के भीतर क्रेन न चलाएं", "गोलपोस्ट व फ्लैगमैन तैनात करें"),
                dosEn = listOf("Request electrical isolation when work is near lines", "Keep ground crew clear of crane outriggers"),
                dosHi = listOf("लाइन के पास आवश्यक कार्य से पहले बिजली आइसोलेशन करवाएं", "कर्मचारियों को आउटरीगर से दूर रखें"),
                dontsEn = listOf("Never swing boom beneath low overhead lines", "Never touch a crane contacting a power line"),
                dontsHi = listOf("ओवरहेड तारों के नीचे क्रेन बूम न ले जाएं", "तार से छूई क्रेन को कभी हाथ न लगाएं"),
                requiredPpeEn = listOf("Helmet", "Safety Shoes", "High-Vis Vest"),
                requiredPpeHi = listOf("सेफ्टी हेलमेट", "सेफ्टी शूज", "हाई-विजिबिलिटी जैकेट")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_lifting_crane",
            category = SafetyLibraryCategory.LIFTING_RIGGING,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Crane & Mechanical Lifting",
            titleEn = "Safe Crane Operation, Suspended Loads & Rigging Practices",
            titleHi = "सुरक्षित क्रेन संचालन, लटकता भार एवं रिगिंग नियम",
            shortDescriptionEn = "Ground compaction & outriggers with spreader pads, certified color-coded tackles, SWL compliance, 2 tag lines, single signalman, and rigging above center of gravity.",
            shortDescriptionHi = "मजबूत जमीन व आउटरीगर पैड, प्रमाणित रंग-कोडित स्लिंग, SWL पालन, 2 टैगलाइन, एकल सिग्नलमैन और गुरुत्वाकर्षण केंद्र के ऊपर रिगिंग।",
            safetyMessageEn = "Never stand near or under a suspended load — NEVER ride on loads or exceed SWL.",
            safetyMessageHi = "लटकते हुए भार के पास या नीचे कभी न खड़े हों — भार पर सवारी करना और SWL से अधिक भार उठाना सख्त मना है।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 23–24; Passport pp. 24–26",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Crane overturning on soft ground or overloaded boom", "Load drop from uninspected slings or shackle pin rolling", "Crushing workers beneath suspended load"),
                hazardsHi = listOf("कच्ची जमीन या ओवरलोड से क्रेन पलटना", "खराब स्लिंग या पिन रोल होने से भार गिरना", "लटकते भार के नीचे दबने का खतरा"),
                preventiveControlsEn = listOf(
                    "Verify load weight against crane load chart and plainly marked SWL",
                    "Compact ground, extend outriggers fully on spreader pads, check alarms & SLI",
                    "Inspect all slings & shackles for TPI certification and valid color code; use edge softeners",
                    "Rig above center of gravity; pack shackle pins with washers",
                    "Barricade lift zone, use minimum 2 tag lines, follow ONE qualified signalman only"
                ),
                preventiveControlsHi = listOf(
                    "भार का सटीक वजन जांचें और अंकित SWL से अधिक भार न उठाएं",
                    "जमीन समतल हो और आउटरीगर स्प्रेडर पैड पर पूरी तरह फैले हों",
                    "स्लिंग व शैकल का TPI प्रमाणपत्र व कलर कोड जांचें",
                    "गुरुत्वाकर्षण केंद्र के ऊपर रिगिंग करें",
                    "लिफ्टिंग क्षेत्र बैरिकेड करें, 2 टैगलाइन उपयोग करें और केवल एक सिग्नलमैन का संकेत मानें"
                ),
                dosEn = listOf("Discuss lifting plan with full rigging crew", "Use minimum 2 tag lines"),
                dosHi = listOf("लिफ्ट से पहले टीम के साथ लिफ्टिंग प्लान साझा करें", "न्यूनतम 2 टैगलाइन उपयोग करें"),
                dontsEn = listOf("Never lift over people or walk beneath suspended load", "Never travel on cranes, forklifts, or trailers"),
                dontsHi = listOf("किसी व्यक्ति के ऊपर भार न उठाएं", "क्रेन या फोर्कलिफ्ट पर सवारी न करें"),
                requiredPpeEn = listOf("Safety Helmet", "High-Vis Vest", "Leather Rigging Gloves", "Steel-Toe Safety Shoes"),
                requiredPpeHi = listOf("सेफ्टी हेलमेट", "हाई-विजिबिलिटी जैकेट", "चमड़े के रिगिंग दस्ताने", "स्टील-टो सेफ्टी शूज")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_rigging_cog",
            category = SafetyLibraryCategory.LIFTING_RIGGING,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Rigging & Slinging",
            titleEn = "Rigging Center of Gravity & Shackle Pin Safety",
            titleHi = "रिगिंग गुरुत्वाकर्षण केंद्र एवं शैकल पिन सुरक्षा",
            shortDescriptionEn = "Visual do's and don'ts showing stable rigging above center of gravity, packing shackle pins with washers, and preventing pin roll-out.",
            shortDescriptionHi = "भार को स्थिर रखने के लिए गुरुत्वाकर्षण केंद्र के ऊपर रिगिंग, वॉशर पैकिंग और पिन रोल से बचाव।",
            safetyMessageEn = "Attach rigging above the center of gravity and centralize shackle loads to prevent slippage.",
            safetyMessageHi = "भार स्थिर रखने हेतु गुरुत्वाकर्षण केंद्र के ऊपर रिगिंग करें और शैकल पिन को केंद्रित रखें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Page 26",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Load tilting when rigged off center of gravity", "Shackle pin unscrewing from sling friction"),
                hazardsHi = listOf("केंद्र से हटकर रिगिंग पर भार पलटना", "स्लिंग घर्षण से शैकल पिन खुलना"),
                preventiveControlsEn = listOf("Attach hook directly above center of gravity", "Pack shackle pin with washers to centralize load", "Orient shackle bow to prevent pin roll"),
                preventiveControlsHi = listOf("हुक को गुरुत्वाकर्षण केंद्र के ठीक ऊपर जोड़ें", "पिन को वॉशर से पैक करें", "शैकल सही दिशा में लगाएं"),
                dosEn = listOf("Verify TPI certification and perform a low trial lift"),
                dosHi = listOf("TPI प्रमाणपत्र जांचें और हल्का ट्रायल लिफ्ट करें"),
                dontsEn = listOf("Never side-load bow shackles or pull slings from under resting loads"),
                dontsHi = listOf("शैकल पर तिरछा भार न डालें"),
                requiredPpeEn = listOf("Leather Rigging Gloves", "Helmet", "Safety Shoes", "High-Vis Vest"),
                requiredPpeHi = listOf("चमड़े के दस्ताने", "सेफ्टी हेलमेट", "सेफ्टी शूज", "हाई-विजिबिलिटी जैकेट")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_hand_power_tools",
            category = SafetyLibraryCategory.TOOLS_EQUIPMENT,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Hand & Power Tools",
            titleEn = "Safe Use of Hand Tools, Power Tools & Machinery",
            titleHi = "हैंड टूल्स, पावर टूल्स एवं मशीनरी सुरक्षा",
            shortDescriptionEn = "Machine guard integrity, pre-use inspection, no mushroomed chisel/hammer heads, fitted file handles, double-insulated grounded power tools, and no compressed-air cleaning.",
            shortDescriptionHi = "मशीन गार्ड की सुरक्षा, उपयोग पूर्व जांच, मशरूम हेड रहित हथौड़े/छेनी, हैंडल लगी फाइल और ग्राउंडेड पावर टूल्स।",
            safetyMessageEn = "Never remove a safety guard — inspect every tool before use and tag defective tools out of service.",
            safetyMessageHi = "मशीन का सेफ्टी गार्ड कभी न हटाएं — उपयोग से पहले हर औजार जांचें और खराब औजार तुरंत हटाएं।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 18, 20–21; Passport pp. 30–33",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Amputation in unguarded rotating machines", "Flying metal chips from mushroomed hammer/chisel heads", "Electric shock from damaged cords or wet floors", "Eye/air injury from compressed air"),
                hazardsHi = listOf("बिना गार्ड घूमती मशीन में फंसने का खतरा", "मशरूम हेड हथौड़े/छेनी से टुकड़े उछलना", "गीले फर्श या कटे तार से करंट", "कम्प्रेस्ड एयर से गंभीर चोट"),
                preventiveControlsEn = listOf(
                    "Only trained authorized personnel operate machinery or power tools",
                    "Keep all machine & grinder guards in place at all times",
                    "Pull mushroomed impact heads, cracked handles, or sprung wrenches out of service",
                    "Use double-insulated/grounded 3-prong power tools with ELCB; never operate standing in water",
                    "Avoid loose clothing near rotating equipment; never use compressed air to clean clothes"
                ),
                preventiveControlsHi = listOf(
                    "केवल प्रशिक्षित व्यक्ति ही मशीन या पावर टूल चलाएं",
                    "सभी मशीन व ग्राइंडर गार्ड हमेशा लगे रहें",
                    "मशरूम हेड, फटे हैंडल या ढीले स्पैनर तुरंत हटाएं",
                    "डबल-इंसुलेटेड/ग्राउंडेड पावर टूल ELCB के साथ उपयोग करें; पानी में न चलाएं",
                    "घूमती मशीन के पास ढीले कपड़े न पहनें; कपड़े साफ करने हेतु कम्प्रेस्ड एयर न उपयोग करें"
                ),
                dosEn = listOf("Wear eye/face protection for all grinding & striking", "Use each tool strictly for its designed purpose"),
                dosHi = listOf("ग्राइंडिंग व हथौड़े कार्य में आंख/चेहरे की सुरक्षा पहनें", "हर औजार उसके निर्धारित कार्य में उपयोग करें"),
                dontsEn = listOf("Never use compressed air to dust clothing", "Never operate tools with missing guards"),
                dontsHi = listOf("कपड़े साफ करने कम्प्रेस्ड एयर न उपयोग करें", "बिना गार्ड उपकरण न चलाएं"),
                requiredPpeEn = listOf("Safety Glasses / Face Shield", "Leather/Cut-Resistant Gloves", "Safety Shoes", "Earplugs"),
                requiredPpeHi = listOf("सेफ्टी ग्लासेस / फेस शील्ड", "सुरक्षा दस्ताने", "सेफ्टी शूज", "ईयरप्लग")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_manual_handling",
            category = SafetyLibraryCategory.TOOLS_EQUIPMENT,
            contentType = LibraryContentType.INFOGRAPHIC,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Manual Material Handling",
            titleEn = "Safe Manual Handling — Lift with Your Legs, Not Your Back",
            titleHi = "सुरक्षित मैनुअल हैंडलिंग — पीठ से नहीं, पैरों से उठाएं",
            shortDescriptionEn = "Seven ergonomic steps for safe manual lifting: plan the lift, know the weight, adopt good posture, firm grip, no jerking, keep load close, and team-lift heavy items.",
            shortDescriptionHi = "सुरक्षित भार उठाने के 7 नियम: योजना बनाएं, वजन जांचें, सही मुद्रा रखें, मजबूत पकड़ बनाएं, झटका न दें और भारी सामान मिलकर उठाएं।",
            safetyMessageEn = "Plan the lift, bend your knees, keep the load close, and ask for help on heavy loads.",
            safetyMessageHi = "भार उठाने की योजना बनाएं, घुटने मोड़ें, भार शरीर के पास रखें और भारी सामान के लिए मदद लें।",
            sourceDocument = SRC_HANDBOOK,
            sourcePages = "Page 22",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Lower back sprains and spinal disc injuries", "Tripping when stacked loads block vision", "Hand/foot crushing"),
                hazardsHi = listOf("कमर में मोच और रीढ़ की चोट", "ऊंचा सामान ढोने से फिसलना", "भार गिरने से हाथ-पैर दबना"),
                preventiveControlsEn = listOf("1. Plan the lift & clear path", "2. Bend knees, keep back straight", "3. Get a firm grip with gloves", "4. Lift smoothly with legs — no jerking", "5. Pivot feet instead of twisting spine", "6. Keep load close to body", "7. Team-lift or use trolleys for heavy loads"),
                preventiveControlsHi = listOf("1. उठाने की योजना बनाएं", "2. घुटने मोड़ें, पीठ सीधी रखें", "3. दस्तानों के साथ मजबूत पकड़ बनाएं", "4. झटका न दें — पैरों से उठाएं", "5. कमर न मोड़ें, पैर घुमाकर चलें", "6. भार शरीर के पास रखें", "7. भारी सामान के लिए मदद या ट्रॉली लें"),
                dosEn = listOf("Test load weight before lifting", "Ask a co-worker to assist with heavy items"),
                dosHi = listOf("उठाने से पहले वजन जांचें", "भारी सामान के लिए सहकर्मी की मदद लें"),
                dontsEn = listOf("Never bend from waist with straight legs", "Never stack boxes blocking line of sight"),
                dontsHi = listOf("सीधे पैरों से कमर झुकाकर न उठाएं", "आगे का रास्ता ढकने जितना ऊंचा सामान न उठाएं"),
                requiredPpeEn = listOf("Safety Shoes", "Grip/Cut-Resistant Gloves", "Safety Helmet"),
                requiredPpeHi = listOf("सेफ्टी शूज", "सुरक्षा दस्ताने", "सेफ्टी हेलमेट")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_hot_work",
            category = SafetyLibraryCategory.FIRE_EMERGENCY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Hot Work (Welding & Gas Cutting)",
            titleEn = "Hot Work Safety — Welding, Gas Cutting & Spark Containment",
            titleHi = "हॉट वर्क सुरक्षा — वेल्डिंग, गैस कटिंग एवं चिंगारी नियंत्रण",
            shortDescriptionEn = "Fire blankets over immovable combustibles, upright chained gas cylinders, soap-water leak tests, dual-end flashback arrestors, and standby fire extinguishers.",
            shortDescriptionHi = "ज्वलनशील सामग्री पर फायर ब्लैंकेट, चेन से बंधे गैस सिलेंडर, साबुन पानी से लीक जांच, फ्लैशबैक अरेस्टर और अग्निशामक यंत्र।",
            safetyMessageEn = "Remove flammables, fit flashback arrestors at both ends, and keep a fire extinguisher at arm's reach.",
            safetyMessageHi = "ज्वलनशील पदार्थ हटाएं, दोनों सिरों पर फ्लैशबैक अरेस्टर लगाएं और अग्निशामक यंत्र पास रखें।",
            sourceDocument = SRC_HANDBOOK,
            sourcePages = "Page 19",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Fires ignited by welding sparks or slag", "Gas cylinder explosion or flashback into hoses", "Arc eye burns and hot-metal skin burns"),
                hazardsHi = listOf("वेल्डिंग की चिंगारी से आग", "गैस सिलेंडर विस्फोट या फ्लैशबैक", "आर्क फ्लैश से आंख व त्वचा जलना"),
                preventiveControlsEn = listOf(
                    "Clear combustibles; cover immovable machinery with certified fire blankets",
                    "Chain gas cylinders upright in racks",
                    "Test gas hose joints for leaks with soap water ONLY",
                    "Install flashback arrestors at BOTH torch end and cylinder regulator end",
                    "Keep inspected fire extinguisher ready at hot work point"
                ),
                preventiveControlsHi = listOf(
                    "ज्वलनशील पदार्थ हटाएं व फायर ब्लैंकेट लगाएं",
                    "गैस सिलेंडर रैक में सीधा खड़ा कर चेन से बांधें",
                    "गैस रिसाव की जांच केवल साबुन के पानी से करें",
                    "टॉर्च और सिलेंडर दोनों सिरों पर फ्लैशबैक अरेस्टर लगाएं",
                    "कार्यस्थल पर कार्यशील अग्निशामक यंत्र तैयार रखें"
                ),
                dosEn = listOf("Obtain valid Hot Work PTW prior to starting", "Monitor for smoldering sparks after work"),
                dosHi = listOf("वैध हॉट वर्क परमिट लें", "काम के बाद चिंगारी की जांच करें"),
                dontsEn = listOf("Never test gas leaks with flame", "Never weld without fire blankets and standby extinguisher"),
                dontsHi = listOf("आग या माचिस से गैस रिसाव न जांचें", "फायर ब्लैंकेट और अग्निशामक के बिना वेल्डिंग न करें"),
                requiredPpeEn = listOf("Welding Helmet/Shield", "FR Apron / Boiler Suit", "Welders Leather Gloves", "Safety Shoes"),
                requiredPpeHi = listOf("वेल्डिंग शील्ड", "अग्निरोधक एप्रन", "चमड़े के वेल्डिंग दस्ताने", "सेफ्टी शूज")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_fire_pass",
            category = SafetyLibraryCategory.FIRE_EMERGENCY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Fire Prevention & Firefighting",
            titleEn = "Fire Emergency Action & P.A.S.S. Extinguisher Poster",
            titleHi = "आग आपात स्थिति एवं P.A.S.S. अग्निशामक यंत्र उपयोग पोस्टर",
            shortDescriptionEn = "Immediate fire discovery steps (Manual Call Point, extinguish only if trained & safe, assemble, leave belongings) and the 4-step PASS method.",
            shortDescriptionHi = "आग दिखने पर तुरंत उठाए जाने वाले कदम और अग्निशामक यंत्र चलाने की 4-चरणीय P.A.S.S. विधि।",
            safetyMessageEn = "Remember P.A.S.S. (Pull, Aim, Squeeze, Sweep) — Do NOT fight fire unless trained and confident.",
            safetyMessageHi = "P.A.S.S. याद रखें (पिन खींचें, लक्षित करें, लीवर दबाएं, घुमाएं) — प्रशिक्षित न हों तो आग बुझाने का प्रयास न करें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook p. 28; Passport p. 55",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Rapid fire spread around combustibles", "Electrocution from water/foam on electrical fires", "Smoke inhalation"),
                hazardsHi = listOf("तेज आग फैलना", "बिजली की आग पर पानी/फोम से करंट", "धुएं से दम घुटना"),
                preventiveControlsEn = listOf(
                    "On seeing fire: Activate Manual Call Point -> Extinguish ONLY if trained & safe -> Walk calmly to Assembly Point",
                    "PASS: P - Pull pin; A - Aim at base of fire; S - Squeeze lever; S - Sweep side to side",
                    "NEVER use water or foam on electrical fires; keep extinguishers unobstructed"
                ),
                preventiveControlsHi = listOf(
                    "आग दिखने पर: कॉल प्वाइंट चालू करें -> प्रशिक्षित होने पर अग्निशामक उपयोग करें -> असेंबली प्वाइंट पहुंचें",
                    "P.A.S.S.: पिन खींचें, आधार पर निशाना लगाएं, लीवर दबाएं, दाएं-बाएं घुमाएं",
                    "बिजली की आग पर पानी/फोम कभी न डालें; अग्निशामक बाधा-मुक्त रखें"
                ),
                dosEn = listOf("Know nearest extinguisher & call point locations", "Aim at base of flames"),
                dosHi = listOf("निकटतम अग्निशामक व कॉल प्वाइंट जानें", "आग के आधार पर निशाना लगाएं"),
                dontsEn = listOf("Never use water/foam on live electrical fires", "Never stop to collect personal items"),
                dontsHi = listOf("बिजली की आग पर पानी/फोम न डालें", "निजी सामान के लिए न रुकें"),
                requiredPpeEn = listOf("Standard Site PPE"),
                requiredPpeHi = listOf("सामान्य साइट पीपीई")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_emergency_evacuation",
            category = SafetyLibraryCategory.FIRE_EMERGENCY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Emergency Evacuation",
            titleEn = "Emergency Response, Siren Codes & Safe Evacuation",
            titleHi = "आपातकालीन प्रतिक्रिया, सायरन संकेत एवं सुरक्षित निकासी",
            shortDescriptionEn = "Step-by-step site evacuation procedure when an alarm sounds, wind-direction upwind exit during gas leaks, siren signals, and First Aid reporting.",
            shortDescriptionHi = "आपातकालीन अलार्म बजने पर निकासी निर्देश, गैस रिसाव में हवा की दिशा का ध्यान, सायरन संकेत और प्राथमिक उपचार।",
            safetyMessageEn = "Stop work, switch off equipment if safe, stay calm, never use lifts, and walk to the Assembly Point.",
            safetyMessageHi = "काम बंद करें, सुरक्षित हो तो मशीन बंद करें, घबराएं नहीं, लिफ्ट न लें और असेंबली प्वाइंट पहुंचें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook p. 29; Passport pp. 4–5",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Panic or lift entrapment during evacuation", "Walking downwind into a gas cloud", "Missing personnel headcount"),
                hazardsHi = listOf("भगदड़ या लिफ्ट में फंसना", "गैस रिसाव की दिशा में चलना", "हेडकाउंट में कमी"),
                preventiveControlsEn = listOf(
                    "Emergency Siren: 3x wailing (10s ON / 5s OFF); All-Clear: continuous 60s siren",
                    "Stop work, shut down equipment if safe, never use lifts, walk calmly to nearest Assembly Point",
                    "For gas leaks, check wind direction and move UPWIND to Assembly Point",
                    "Remain at Assembly Point until official All-Clear"
                ),
                preventiveControlsHi = listOf(
                    "आपात सायरन: 3 बार उतार-चढ़ाव (10s चालू / 5s बंद); ऑल-क्लियर: लगातार 60s सायरन",
                    "काम बंद करें, लिफ्ट न लें, शांत होकर असेंबली प्वाइंट पहुंचें",
                    "गैस रिसाव में हवा के विपरीत (अपविंड) मार्ग से निकलें",
                    "आधिकारिक ऑल-क्लियर तक असेंबली प्वाइंट पर रहें"
                ),
                dosEn = listOf("Know nearest exit, wind sock & Assembly Point", "Assist coworkers safely"),
                dosHi = listOf("अपना निकटतम निकास व असेंबली प्वाइंट जानें", "साथियों की सुरक्षित निकासी में मदद करें"),
                dontsEn = listOf("Never use lifts during an emergency", "Never leave Assembly Point before All-Clear"),
                dontsHi = listOf("आपातकाल में लिफ्ट न लें", "ऑल-क्लियर से पहले असेंबली प्वाइंट न छोड़ें"),
                requiredPpeEn = listOf("Keep Mandatory Site PPE On During Evacuation"),
                requiredPpeHi = listOf("निकासी के दौरान साइट पीपीई पहने रखें")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_confined_space",
            category = SafetyLibraryCategory.CONFINED_SPACE,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Confined Space Entry",
            titleEn = "Confined Space Entry Safety & Atmospheric Testing",
            titleHi = "सीमित स्थान (कन्फाइंड स्पेस) सुरक्षा एवं वायु परीक्षण",
            shortDescriptionEn = "Examples of confined spaces (vessels, excavations > 1.2 m, tanks, sumps, sewers, pipes) and mandatory entry controls including O2 19.5%–23.5% testing and 24V lighting.",
            shortDescriptionHi = "सीमित स्थान के उदाहरण और अनिवार्य प्रवेश नियंत्रण (ऑक्सीजन 19.5%–23.5%, 24V लैंप और अटेंडेंट)।",
            safetyMessageEn = "DANGER — Do NOT enter any confined space without PTW, gas test (O2 19.5%–23.5%), isolation, and standby attendant.",
            safetyMessageHi = "खतरा — बिना PTW, गैस जांच (O2 19.5%–23.5%), आइसोलेशन और अटेंडेंट के प्रवेश न करें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 28–29",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Oxygen deficiency (<19.5%) or enrichment (>23.5%)", "Toxic/flammable gases", "Electrocution in damp spaces", "Entrapment"),
                hazardsHi = listOf("ऑक्सीजन की कमी (<19.5%) या अधिकता", "जहरीली/ज्वलनशील गैस", "नमी में उच्च वोल्टेज से करंट", "भीतर फंस जाना"),
                preventiveControlsEn = listOf(
                    "Obtain approved Confined Space PTW; trained medically fit entrants only",
                    "Isolate all connected lines/machinery",
                    "Pre-entry gas test: O2 must be 19.5%–23.5%, zero toxic/flammable gas",
                    "Use 24V safe lamps ONLY; station dedicated Attendant & rescue tripod outside"
                ),
                preventiveControlsHi = listOf(
                    "स्वीकृत Confined Space PTW लें; केवल प्रशिक्षित कर्मी प्रवेश करें",
                    "सभी जुड़ी लाइनें और मशीनें आइसोलेट करें",
                    "प्रवेश से पहले वायु जांच: O2 19.5%–23.5% अनिवार्य",
                    "केवल 24 वोल्ट लैंप उपयोग करें और बाहर अटेंडेंट व रेस्क्यू टीम रखें"
                ),
                dosEn = listOf("Maintain continuous communication with Attendant", "Log entry/exit times"),
                dosHi = listOf("अटेंडेंट से निरंतर संपर्क रखें", "प्रवेश व निकास समय दर्ज करें"),
                dontsEn = listOf("Never attempt unequipped rescue", "Never take 230V lamps or gas cylinders inside"),
                dontsHi = listOf("बिना बचाव उपकरण अंदर न जाएं", "230V लैंप या गैस सिलेंडर अंदर न ले जाएं"),
                requiredPpeEn = listOf("Full-Body Rescue Harness", "Gas Detector", "Helmet w/ Chin Strap", "24V Lamp"),
                requiredPpeHi = listOf("रेस्क्यू हार्नेस", "गैस डिटेक्टर", "चिन स्ट्रैप हेलमेट", "24V लैंप")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_deep_excavation",
            category = SafetyLibraryCategory.EXCAVATION,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Excavation & Trenching",
            titleEn = "Deep Excavation & Trench Protection Poster",
            titleHi = "गहरी खुदाई एवं ट्रेंच सुरक्षा पोस्टर",
            shortDescriptionEn = "Excavation clearance certificate, bilingual signs, hard barricading, sloping > 1.2 m, crane >= 2 m setback, spoil pile >= 1.8 m setback, safe access, and dewatering.",
            shortDescriptionHi = "खुदाई अनुमति, द्विभाषी संकेत, हार्ड बैरिकेडिंग, 1.2 मीटर से अधिक पर ढलान, क्रेन 2 मीटर और मिट्टी 1.8 मीटर दूर।",
            safetyMessageEn = "Protect every trench deeper than 1.2 m — keep cranes >= 2 m and excavated soil >= 1.8 m away from the edge.",
            safetyMessageHi = "1.2 मीटर से अधिक गहरी खुदाई में ढलान दें — क्रेन 2 मीटर और मिट्टी 1.8 मीटर दूर रखें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 11, 15, 23, 34–35",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Trench wall collapse and engulfment", "Striking underground cables/pipes (>0.3 m)", "Crane/spoil pile surcharge collapsing walls"),
                hazardsHi = listOf("खुदाई की दीवार ढहना", "भूमिगत केबल या पाइप से टकराना", "किनारे पर क्रेन/मिट्टी से दीवार गिरना"),
                preventiveControlsEn = listOf(
                    "Written excavation clearance & PTW before digging > 0.3 m",
                    "Hard barricading, EN/HI signs, and proper lighting",
                    "Sloping, benching, or shoring mandatory if depth > 1.2 m",
                    "Keep cranes >= 2 m and excavated soil >= 1.8 m from edge; provide safe ladder/plank access & dewatering"
                ),
                preventiveControlsHi = listOf(
                    "खुदाई से पहले लिखित क्लीयरेंस और PTW लें",
                    "हार्ड बैरिकेडिंग, हिंदी-अंग्रेजी संकेत और रोशनी लगाएं",
                    "1.2 मीटर से अधिक गहरी खुदाई पर ढलान या शोरिंग अनिवार्य",
                    "क्रेन 2 मीटर और मिट्टी 1.8 मीटर दूर रखें; सुरक्षित सीढ़ी व जल निकासी दें"
                ),
                dosEn = listOf("Inspect trench walls daily and after rain", "Treat deep restricted pits > 1.2 m as Confined Space"),
                dosHi = listOf("प्रतिदिन व बारिश के बाद दीवारें जांचें", "1.2 मीटर से गहरे गड्ढे में सीमित स्थान नियम लागू करें"),
                dontsEn = listOf("Never enter unshored pits > 1.2 m", "Never park vehicles near trench edge"),
                dontsHi = listOf("बिना शोरिंग 1.2 मीटर से गहरे गड्ढे में न उतरें", "किनारे के पास वाहन न खड़ा करें"),
                requiredPpeEn = listOf("Safety Helmet", "High-Vis Vest", "Safety Shoes / Gumboots", "Gloves"),
                requiredPpeHi = listOf("सेफ्टी हेलमेट", "हाई-विजिबिलिटी जैकेट", "सेफ्टी शूज / गमबूट", "दस्ताने")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_chemical_safety",
            category = SafetyLibraryCategory.CHEMICAL_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Chemical Handling & Storage",
            titleEn = "Chemical Safety, SDS/MSDS & Spill Containment",
            titleHi = "रासायनिक सुरक्षा, SDS/MSDS एवं स्पिल नियंत्रण",
            shortDescriptionEn = "Full chemical PPE, prominently displayed MSDS/SDS, upright flammable drums on drip trays, emergency eyewash/shower response, and labeled chemical storerooms.",
            shortDescriptionHi = "पूर्ण रासायनिक पीपीई, प्रमुख स्थान पर MSDS/SDS, ड्रिप ट्रे पर सीधे ड्रम, आपातकालीन आई-वॉश और लेबल भंडारण।",
            safetyMessageEn = "Never touch chemicals with bare hands — always read the SDS and keep drums upright on drip trays.",
            safetyMessageHi = "रसायनों को कभी नंगे हाथों से न छुएं — हमेशा SDS पढ़ें और ड्रमों को ड्रिप ट्रे पर सीधा रखें।",
            sourceDocument = SRC_HANDBOOK,
            sourcePages = "Pages 12, 25",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Skin burns and eye injury from splashes", "Toxic vapour inhalation", "Flammable fires and environmental spills"),
                hazardsHi = listOf("छींटों से त्वचा व आंख जलना", "विषैली वाष्प", "आग और पर्यावरण प्रदूषण"),
                preventiveControlsEn = listOf(
                    "Wear PVC/Neoprene/Nitrile gloves, chemical splash goggles, face shield & apron",
                    "Display MSDS/SDS prominently at the work area",
                    "Keep flammable drums upright on secondary containment drip trays",
                    "On splash, immediately flush at nearest emergency shower/eyewash until help arrives"
                ),
                preventiveControlsHi = listOf(
                    "PVC/नियोप्रीन/नाइट्राइल दस्ताने, चश्मा, फेस शील्ड व एप्रन पहनें",
                    "कार्यस्थल पर MSDS/SDS प्रमुखता से प्रदर्शित करें",
                    "ज्वलनशील ड्रम ड्रिप ट्रे पर सीधे रखें",
                    "छींटे पड़ने पर तुरंत वाटर शावर/आई-वॉश से लगातार धोएं"
                ),
                dosEn = listOf("Verify eyewash/shower location before work", "Keep spill kit & extinguisher nearby"),
                dosHi = listOf("कार्य से पहले आई-वॉश/शावर का स्थान जानें", "स्पिल किट व अग्निशामक पास रखें"),
                dontsEn = listOf("Never store chemicals in drinking-water bottles", "Never mix incompatible chemicals"),
                dontsHi = listOf("पानी की बोतलों में रसायन न रखें", "असंगत रसायनों को न मिलाएं"),
                requiredPpeEn = listOf("PVC / Nitrile Gloves", "Chemical Splash Goggles", "Face Shield", "Chemical Apron"),
                requiredPpeHi = listOf("PVC / नाइट्राइल दस्ताने", "रासायनिक चश्मा", "फेस शील्ड", "एप्रन")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_housekeeping_storage",
            category = SafetyLibraryCategory.HOUSEKEEPING_STORAGE,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Housekeeping & Material Stacking",
            titleEn = "Good Housekeeping & Safe Material Stacking",
            titleHi = "उत्तम हाउसकीपिंग एवं सुरक्षित सामग्री भंडारण",
            shortDescriptionEn = "Stack materials >= 150 mm above ground, cordon off storage areas, tie & wedge pipes/cable drums against roll-over, and perform 30-min end-of-shift housekeeping.",
            shortDescriptionHi = "जमीन से 150 मिमी ऊपर भंडारण, बैरिकेडिंग, पाइप व केबल ड्रम पर वेज और कार्य समाप्ति से 30 मिनट पहले सफाई।",
            safetyMessageEn = "A clean site is a safe site — clean up after every task and 30 minutes before shift end.",
            safetyMessageHi = "स्वच्छ कार्यस्थल ही सुरक्षित कार्यस्थल है — हर कार्य के बाद और शिफ्ट समाप्ति से 30 मिनट पहले सफाई करें।",
            sourceDocument = "$SRC_HANDBOOK; $SRC_PASSPORT",
            sourcePages = "Handbook pp. 26–27; Passport pp. 16, 37",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Trips and falls over scattered materials", "Rolling pipes or unwedged cable drums", "Fire load from waste"),
                hazardsHi = listOf("बिखरी सामग्री से फिसलना", "लुढ़कते पाइप या केबल ड्रम", "जमा कचरे से आग"),
                preventiveControlsEn = listOf(
                    "Stack materials neatly >= 150 mm above ground in cordoned, labeled zones",
                    "Tie stacked pipes and wedge pipes & cable drums to prevent roll-over",
                    "Segregate scrap into labeled bins and perform housekeeping after each job & 30 min before shift end"
                ),
                preventiveControlsHi = listOf(
                    "सामग्री जमीन से 150 मिमी ऊपर चिह्नित स्थान पर रखें",
                    "पाइप व केबल ड्रम पर हमेशा चोक/वेज लगाएं",
                    "कचरा अलग बिन में डालें और शिफ्ट समाप्ति से 30 मिनट पहले सफाई करें"
                ),
                dosEn = listOf("Choke both sides of stacked pipes and drums", "Keep walkways unobstructed"),
                dosHi = listOf("पाइपों व ड्रमों के दोनों ओर वेज लगाएं", "पैदल मार्ग साफ रखें"),
                dontsEn = listOf("Never scatter cables or offcuts across walkways", "Never leave protruding nails"),
                dontsHi = listOf("पैदल मार्ग पर तार या मलबा न बिखेरें", "उभरी कीलें न छोड़ें"),
                requiredPpeEn = listOf("Safety Shoes", "Cut-Resistant Gloves", "Safety Helmet", "High-Vis Vest"),
                requiredPpeHi = listOf("सेफ्टी शूज", "कट-रेसिस्टेंट दस्ताने", "सेफ्टी हेलमेट", "हाई-विजिबिलिटी जैकेट")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_environmental_safety",
            category = SafetyLibraryCategory.ENVIRONMENTAL_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Environmental Protection & Waste",
            titleEn = "Safe Environment, Dust Control & Waste Segregation",
            titleHi = "सुरक्षित पर्यावरण, धूल नियंत्रण एवं कचरा प्रबंधन",
            shortDescriptionEn = "Proper disposal of used masks and site waste, zero littering, sanitary washroom use, green safety nets for dust suppression, and material reuse.",
            shortDescriptionHi = "उपयोग किए गए मास्क का कूड़ेदान में निपटान, शौचालय का उपयोग, धूल रोकने हेतु ग्रीन नेट और सामग्री का पुनः उपयोग।",
            safetyMessageEn = "Protect our environment — segregate waste, suppress dust, and never litter on site.",
            safetyMessageHi = "पर्यावरण की रक्षा करें — कचरा अलग रखें, धूल रोकें और साइट पर गंदगी न फैलाएं।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 11, 36–37",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Airborne construction dust", "Bio-hygiene hazards from littering", "Soil/water pollution from spills"),
                hazardsHi = listOf("निर्माण धूल से श्वसन समस्याएं", "गंदगी से संक्रमण", "रिसाव से भूमि/जल प्रदूषण"),
                preventiveControlsEn = listOf(
                    "Dispose of used masks & waste strictly in covered dustbins",
                    "Use designated washrooms; zero littering anywhere on site",
                    "Install green debris nets for dust suppression and segregate metal/general waste"
                ),
                preventiveControlsHi = listOf(
                    "मास्क व कचरा ढके कूड़ेदान में डालें",
                    "केवल निर्धारित शौचालय उपयोग करें",
                    "धूल रोकने हेतु ग्रीन नेट लगाएं और कचरा छांटें"
                ),
                dosEn = listOf("Use labeled segregated scrap & waste bins", "Report oil/chemical leaks immediately"),
                dosHi = listOf("लेबल लगे कचरा बिन उपयोग करें", "तेल/रसायन रिसाव तुरंत बताएं"),
                dontsEn = listOf("Never burn site waste or dump chemicals in drains"),
                dontsHi = listOf("कचरा न जलाएं और नालियों में रसायन न बहाएं"),
                requiredPpeEn = listOf("Dust Mask", "Gloves", "Safety Glasses"),
                requiredPpeHi = listOf("डस्ट मास्क", "दस्ताने", "सेफ्टी ग्लासेस")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_bbs_10p",
            category = SafetyLibraryCategory.BEHAVIOUR_BASED_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Safety Observation & Coaching",
            titleEn = "Behaviour-Based Safety (BBS) — 10 'P' Rules for Observers",
            titleHi = "व्यवहार आधारित सुरक्षा (BBS) — प्रभावशाली वार्तालाप के 10 नियम",
            shortDescriptionEn = "Ten positive coaching principles (Parikarma through Promise) for constructive peer-to-peer safety observations and reinforcing safe habits.",
            shortDescriptionHi = "सुरक्षित व्यवहार को प्रोत्साहित करने और असुरक्षित आदतों को बदलने के लिए ऑब्जर्वर वार्तालाप के 10 नियम।",
            safetyMessageEn = "Praise safe behaviour, coach unsafe habits respectfully, and watch out for each other.",
            safetyMessageHi = "सुरक्षित व्यवहार की प्रशंसा करें, असुरक्षित व्यवहार को सम्मानपूर्वक बदलें और एक-दूसरे की सुरक्षा का ध्यान रखें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Page 38",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("At-risk shortcuts becoming normalized habits", "Fear-based policing hiding unsafe conditions"),
                hazardsHi = listOf("असुरक्षित शॉर्टकट का आदत बन जाना", "सकारात्मक संवाद के बिना खतरों का छिप जाना"),
                preventiveControlsEn = listOf(
                    "1. Parikarma (Observation round)  2. Prashan (Ask if worker feels safe)",
                    "3. Prashansa (Praise safe habits)  4. Parivartan (Convert unsafe acts constructively)",
                    "5. Prashiksan (Educate/re-train)  6. Pratigya (Commitment not to repeat)",
                    "7. Prarchar (Look out for coworkers)  8. Prathna (Encourage safe behaviour)",
                    "9. Puraskar (Spot recognition)  10. Promise (Mutual observation)"
                ),
                preventiveControlsHi = listOf(
                    "1. परिक्रमा  2. प्रश्न  3. प्रशंसा  4. परिवर्तन  5. प्रशिक्षण",
                    "6. प्रतिज्ञा  7. प्रचार  8. प्रार्थना  9. पुरस्कार  10. वादा (Promise)"
                ),
                dosEn = listOf("Start every safety conversation by recognizing what is done safely"),
                dosHi = listOf("हर सुरक्षा संवाद की शुरुआत सुरक्षित कार्य की प्रशंसा से करें"),
                dontsEn = listOf("Never ignore an unsafe act or use blaming language"),
                dontsHi = listOf("असुरक्षित कार्य अनदेखा न करें और दोषारोपण न करें")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_road_safety",
            category = SafetyLibraryCategory.BEHAVIOUR_BASED_SAFETY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Site & Highway Driving",
            titleEn = "Road Safety — 8 Minimum Mandatory Behaviours",
            titleHi = "रोड सेफ्टी — 8 न्यूनतम अनिवार्य व्यवहार",
            shortDescriptionEn = "Seatbelts for all occupants, zero overspeeding, fit-to-drive checks, zero mobile use while driving, ICE emergency contacts, weather awareness, and highway travel limits.",
            shortDescriptionHi = "सभी यात्रियों हेतु सीट बेल्ट, गति सीमा पालन, वाहन चलाने की योग्यता, मोबाइल निषेध, ICE नंबर और हाईवे यात्रा नियम।",
            safetyMessageEn = "Buckle up, stay off the phone, obey speed limits, and drive only when fit and alert.",
            safetyMessageHi = "सीट बेल्ट पहनें, वाहन चलाते समय मोबाइल न उपयोग करें और हमेशा ट्रैफिक नियमों का पालन करें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 7–8",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("High-speed collisions", "Distracted driving on mobile phones", "Driver fatigue", "Pedestrian-vehicle collisions on site"),
                hazardsHi = listOf("तेज गति दुर्घटना", "मोबाइल पर ध्यान भटकना", "थकान", "साइट पर पैदल यात्रियों से टक्कर"),
                preventiveControlsEn = listOf(
                    "All front & rear occupants wear seatbelts; zero overspeeding",
                    "Zero mobile phone use while driving; save ICE emergency numbers",
                    "Drive only when mentally & physically fit; obey highway hours (6 AM–8 PM, max 350 km/day)",
                    "Pedestrians must stay inside marked walkways on site"
                ),
                preventiveControlsHi = listOf(
                    "सभी सवारियों के लिए सीट बेल्ट अनिवार्य; गति सीमा का पालन करें",
                    "ड्राइविंग में मोबाइल पूर्णतः वर्जित; ICE नंबर सेव रखें",
                    "स्वस्थ और सतर्क होने पर ही वाहन चलाएं; ट्रैफिक नियम मानें",
                    "साइट पर हमेशा चिह्नित पैदल मार्ग पर चलें"
                ),
                dosEn = listOf("Check tyres, brakes & lights before departure"),
                dosHi = listOf("यात्रा से पहले टायर, ब्रेक व लाइट जांचें"),
                dontsEn = listOf("Never drive tired or ride in cargo beds"),
                dontsHi = listOf("थकान में ड्राइविंग न करें और मालवाहक हिस्से में न बैठें")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_stop_work_authority",
            category = SafetyLibraryCategory.STOP_WORK_AUTHORITY,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "All Site Activities",
            titleEn = "Stop Work Authority (SWA) Card",
            titleHi = "स्टॉप वर्क अथॉरिटी (SWA) कार्ड",
            shortDescriptionEn = "Every employee, contractor, and visitor has the full right, responsibility, and authority to STOP any work immediately whenever safety is at risk.",
            shortDescriptionHi = "हर कर्मचारी, ठेकेदार और आगंतुक को यह पूरा अधिकार और जिम्मेदारी है कि सुरक्षा जोखिम में होने पर वह किसी भी कार्य को तुरंत रोक सके।",
            safetyMessageEn = "Speak Up if It's Not Safe — It's a Life Saved.",
            safetyMessageHi = "यदि यह सुरक्षित नहीं है तो आवाज उठाएं — इससे एक जीवन बचता है।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 39–40",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Continuing work when Life-Saving Rules are breached", "Proceeding without valid PTW or training", "Using missing or defective PPE/CPE"),
                hazardsHi = listOf("जीवन रक्षक नियम टूटने पर काम जारी रखना", "बिना परमिट या प्रशिक्षण कार्य", "खराब पीपीई/सीपीई का उपयोग"),
                preventiveControlsEn = listOf(
                    "Stop work immediately if Life-Saving Rules are at risk, crew is untrained, PTW/JSA is missing, PPE is inadequate, or any unsafe act/condition exists",
                    "Inform involved persons -> Report Stop Work to Supervisor & EHS -> Resolve hazard before restarting"
                ),
                preventiveControlsHi = listOf(
                    "जीवन रक्षक नियम, प्रशिक्षण, PTW/JSA या पीपीई में कमी होने पर तुरंत काम रोकें",
                    "संबंधित लोगों को रोकें -> सुपरवाइजर व ईएचएस को बताएं -> समाधान के बाद ही कार्य शुरू करें"
                ),
                dosEn = listOf("Exercise Stop Work Authority without fear of reprisal"),
                dosHi = listOf("बिना किसी डर के स्टॉप वर्क अथॉरिटी का उपयोग करें"),
                dontsEn = listOf("Never pressure anyone to override a Stop Work instruction"),
                dontsHi = listOf("स्टॉप वर्क निर्देश की अनदेखी या दबाव न डालें")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_poster_commissioning_safety",
            category = SafetyLibraryCategory.CLEANROOM_SEMICONDUCTOR,
            contentType = LibraryContentType.POSTER,
            originType = LibraryOriginType.EXTRACTED,
            workActivity = "Commissioning & Live Systems",
            titleEn = "Commissioning Zone Safety — Energized & Pressurized Systems",
            titleHi = "कमीशनिंग क्षेत्र सुरक्षा — सक्रिय विद्युत एवं दाबयुक्त प्रणाली",
            shortDescriptionEn = "10-point commissioning zone safety controls for high-tech cleanroom/semiconductor testing: access control, SIMOPS, LOTO, Arc Flash/Chem PPE, ESD & small-bore tubing protection.",
            shortDescriptionHi = "कमीशनिंग क्षेत्र के 10 सुरक्षा नियम: प्रवेश नियंत्रण, SIMOPS समन्वय, LOTO, आर्क फ्लैश पीपीई, ESD और लाइव पाइपलाइन सुरक्षा।",
            safetyMessageEn = "Unauthorized entry into commissioning zones can cause serious injury or fatality — Respect Restricted Zones.",
            safetyMessageHi = "कमीशनिंग क्षेत्र में अनधिकृत प्रवेश गंभीर चोट या मृत्यु का कारण बन सकता है — प्रतिबंधित क्षेत्रों का सम्मान करें।",
            sourceDocument = SRC_PASSPORT,
            sourcePages = "Pages 41–42",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Electrical shock & Arc Flash from live panels", "High-pressure fluid/gas release & SIMOPS", "Small-bore tubing breakage near live pumps"),
                hazardsHi = listOf("सक्रिय पैनलों से आर्क फ्लैश व करंट", "उच्च दाब रिसाव व SIMOPS", "लाइव पंप के पास ट्यूबिंग टूटना"),
                preventiveControlsEn = listOf(
                    "Authorized trained personnel only with valid ID & PTW; escort visitors",
                    "Coordinate SIMOPS across Commissioning, Operations & Contractors",
                    "Verify LOTO & treat all systems as LIVE; wear FR Arc Flash & Chemical PPE where required",
                    "Know Emergency Shutdown (ESD) locations and protect small-bore tubing & drain valves"
                ),
                preventiveControlsHi = listOf(
                    "केवल अधिकृत व प्रशिक्षित कर्मी वैध आईडी व PTW के साथ प्रवेश करें",
                    "सभी टीमों के बीच SIMOPS समन्वय रखें",
                    "LOTO सत्यापित करें, हर सिस्टम को LIVE मानें व उचित FR/रासायनिक पीपीई पहनें",
                    "ESD स्थान जानें और छोटी ट्यूबिंग व वाल्व की रक्षा करें"
                ),
                dosEn = listOf("Verify ESD locations and clear exit routes before starting"),
                dosHi = listOf("कार्य से पहले ESD और निकास मार्ग जानें"),
                dontsEn = listOf("Never bypass interlocks or enter commissioning zones unescorted"),
                dontsHi = listOf("इंटरलॉक बायपास न करें और बिना अनुमति प्रवेश न करें"),
                requiredPpeEn = listOf("FR Arc Flash Suit", "Chemical Suit", "Face Shield", "Insulated Gloves", "Helmet & Safety Shoes"),
                requiredPpeHi = listOf("FR आर्क फ्लैश सूट", "रासायनिक सूट", "फेस शील्ड", "इंसुलेटेड दस्ताने", "हेलमेट व जूते")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_proposed_cleanroom_gowning",
            category = SafetyLibraryCategory.CLEANROOM_SEMICONDUCTOR,
            contentType = LibraryContentType.INSTRUCTION,
            originType = LibraryOriginType.PROPOSED,
            workActivity = "Cleanroom Protocol & Tool Install",
            titleEn = "Cleanroom Gowning, Raised Metal Floor (RMF) & Contamination Control",
            titleHi = "क्लीनरूम गाउनिंग, रेज्ड मेटल फ्लोर (RMF) एवं संदूषण नियंत्रण",
            shortDescriptionEn = "Cleanroom entry protocol, ESD garments, and raised-floor panel removal barricading during semiconductor tool install.",
            shortDescriptionHi = "सेमीकंडक्टर क्लीनरूम में गाउनिंग, ईएसडी सुरक्षा और रेज्ड मेटल फ्लोर (RMF) पैनल हटाते समय बैरिकेडिंग।",
            safetyMessageEn = "Protect both people and cleanroom integrity — barricade every lifted RMF tile immediately.",
            safetyMessageHi = "कर्मियों और क्लीनरूम की शुद्धता दोनों की रक्षा करें — हटाए गए हर RMF पैनल को तुरंत बैरिकेड करें।",
            sourceDocument = "Cleanroom EHS Guide",
            sourcePages = "RMF Protocol",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Open floor drop hazards when RMF tiles are lifted", "Static discharge (ESD)", "Particle contamination"),
                hazardsHi = listOf("RMF फ्लोर टाइल हटाने पर खुले फर्श में गिरना", "स्टैटिक डिस्चार्ज (ESD)", "कण संदूषण"),
                preventiveControlsEn = listOf("Inspect suction lifters and barricade lifted RMF bays immediately", "Follow full cleanroom gowning sequence and wipe tools with IPA wipes"),
                preventiveControlsHi = listOf("सक्शन लिफ्टर जांचें और खुले RMF बे तुरंत बैरिकेड करें", "निर्धारित गाउनिंग क्रम अपनाएं और औजार साफ करें"),
                dosEn = listOf("Limit simultaneously open RMF tiles"),
                dosHi = listOf("एक समय में खुले RMF टाइल्स सीमित रखें"),
                dontsEn = listOf("Never step over open RMF floor cavities"),
                dontsHi = listOf("खुले RMF गड्ढे को लांघकर न चलें"),
                requiredPpeEn = listOf("ESD Cleanroom Suit", "Cleanroom Gloves", "ESD Safety Boots", "Safety Glasses"),
                requiredPpeHi = listOf("ESD क्लीनरूम सूट", "क्लीनरूम दस्ताने", "ESD सेफ्टी बूट", "सेफ्टी ग्लासेस")
            )
        ),
        SafetyLibraryItem(
            id = "bundled_proposed_semiconductor_gas",
            category = SafetyLibraryCategory.CLEANROOM_SEMICONDUCTOR,
            contentType = LibraryContentType.INSTRUCTION,
            originType = LibraryOriginType.PROPOSED,
            workActivity = "Semiconductor Specialty Gases",
            titleEn = "Semiconductor Toxic Gas Detection & Life Safety Response",
            titleHi = "सेमीकंडक्टर जहरीली गैस पहचान एवं जीवन सुरक्षा प्रतिक्रिया",
            shortDescriptionEn = "Specialty gas hazards (Toxic Gas / Asphyxiation) and immediate Life Safety System evacuation protocols for semiconductor fabs.",
            shortDescriptionHi = "सेमीकंडक्टर प्लांट में जहरीली व दम घोंटने वाली विशेष गैसों से सुरक्षा और आपात निकासी।",
            safetyMessageEn = "Never ignore a toxic gas strobe or horn — evacuate upwind immediately and await ERT clearance.",
            safetyMessageHi = "गैस अलार्म या स्ट्रोब लाइट को कभी अनदेखा न करें — तुरंत हवा के विपरीत दिशा में निकासी करें।",
            sourceDocument = "Semiconductor EHS Guide",
            sourcePages = "Toxic Gas Life Safety",
            details = SafetyLibraryDetails(
                hazardsEn = listOf("Odorless toxic, pyrophoric, or corrosive process gas leaks", "Oxygen displacement from inert purge gases"),
                hazardsHi = listOf("गंधहीन जहरीली या ज्वलनशील गैसों का रिसाव", "निष्क्रिय गैसों से ऑक्सीजन की कमी"),
                preventiveControlsEn = listOf("Verify calibration of gas monitors before sub-fab entry", "Verify line purge, LOTO & gas-line break PTW", "Evacuate upwind on alarm; only SCBA-equipped ERT re-enters"),
                preventiveControlsHi = listOf("सब-फैब प्रवेश से पहले गैस मॉनिटर कैलिब्रेशन जांचें", "लाइन पर्ज, LOTO और परमिट सत्यापित करें", "अलार्म पर अपविंड निकासी करें"),
                dosEn = listOf("Carry calibrated personal O2/toxic gas monitor"),
                dosHi = listOf("कैलिब्रेटेड पर्सनल गैस मॉनिटर साथ रखें"),
                dontsEn = listOf("Never smell a line to check for leaks or bypass LSS sensors"),
                dontsHi = listOf("रिसाव जांचने गैस न सूंघें और सेंसर बायपास न करें"),
                requiredPpeEn = listOf("Personal Gas Monitor", "Chemical/FR PPE per PTW", "Emergency Escape Respirator"),
                requiredPpeHi = listOf("पर्सनल गैस मॉनिटर", "परमिट अनुसार पीपीई", "इमरजेंसी रेस्पिरेटर")
            )
        )
    )
}
