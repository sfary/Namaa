package com.sfary.namaa.adhkar

/**
 * Fixed religious texts. They are Arabic in both interface languages and are never translated.
 *
 * Morning and evening adhkar follow the order and repetitions of "حصن المسلم" (Hisn al-Muslim).
 * Texts are written without diacritics on purpose: a wrong vowel mark changes meaning, and plain
 * text avoids that risk. Every text must be reviewed against a trusted printed source before a
 * release; keys must never change because saved progress refers to them.
 */
data class AdhkarItem(val key: String, val text: String, val repeat: Int, val note: String? = null)

data class BuiltInDhikr(val key: String, val text: String)

enum class AdhkarSessionKind { MORNING, EVENING }

object AdhkarContent {
    const val SOURCE = "حصن المسلم"

    private const val TA3AWWUDH = "أعوذ بالله من الشيطان الرجيم"
    private const val BASMALA = "بسم الله الرحمن الرحيم"

    private val kursi = TA3AWWUDH + "\n" +
        "الله لا إله إلا هو الحي القيوم لا تأخذه سنة ولا نوم له ما في السماوات وما في الأرض " +
        "من ذا الذي يشفع عنده إلا بإذنه يعلم ما بين أيديهم وما خلفهم ولا يحيطون بشيء من علمه إلا بما شاء " +
        "وسع كرسيه السماوات والأرض ولا يؤوده حفظهما وهو العلي العظيم"
    private val ikhlas = "$BASMALA\nقل هو الله أحد\nالله الصمد\nلم يلد ولم يولد\nولم يكن له كفوا أحد"
    private val falaq = "$BASMALA\nقل أعوذ برب الفلق\nمن شر ما خلق\nومن شر غاسق إذا وقب\nومن شر النفاثات في العقد\nومن شر حاسد إذا حسد"
    private val nas = "$BASMALA\nقل أعوذ برب الناس\nملك الناس\nإله الناس\nمن شر الوسواس الخناس\nالذي يوسوس في صدور الناس\nمن الجنة والناس"

    private const val SAYYID_ISTIGHFAR = "اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، " +
        "أعوذ بك من شر ما صنعت، أبوء لك بنعمتك علي، وأبوء بذنبي فاغفر لي، فإنه لا يغفر الذنوب إلا أنت"
    private const val AFINI = "اللهم عافني في بدني، اللهم عافني في سمعي، اللهم عافني في بصري، لا إله إلا أنت. " +
        "اللهم إني أعوذ بك من الكفر والفقر، وأعوذ بك من عذاب القبر، لا إله إلا أنت"
    private const val HASBIYA = "حسبي الله لا إله إلا هو، عليه توكلت، وهو رب العرش العظيم"
    private const val AFW = "اللهم إني أسألك العفو والعافية في الدنيا والآخرة، اللهم إني أسألك العفو والعافية في ديني ودنياي وأهلي ومالي، " +
        "اللهم استر عوراتي، وآمن روعاتي، اللهم احفظني من بين يدي، ومن خلفي، وعن يميني، وعن شمالي، ومن فوقي، " +
        "وأعوذ بعظمتك أن أغتال من تحتي"
    private const val ALIM_AL_GHAYB = "اللهم عالم الغيب والشهادة، فاطر السماوات والأرض، رب كل شيء ومليكه، أشهد أن لا إله إلا أنت، " +
        "أعوذ بك من شر نفسي، ومن شر الشيطان وشركه، وأن أقترف على نفسي سوءا، أو أجره إلى مسلم"
    private const val BISMILLAH_LA_YADURR = "بسم الله الذي لا يضر مع اسمه شيء في الأرض ولا في السماء، وهو السميع العليم"
    private const val RADITU = "رضيت بالله ربا، وبالإسلام دينا، وبمحمد صلى الله عليه وسلم نبيا"
    private const val YA_HAYY = "يا حي يا قيوم، برحمتك أستغيث، أصلح لي شأني كله، ولا تكلني إلى نفسي طرفة عين"
    private const val SUBHAN_BIHAMDIHI = "سبحان الله وبحمده"
    private const val TAHLIL = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير"
    private const val SUBHAN_ADAD = "سبحان الله وبحمده، عدد خلقه، ورضا نفسه، وزنة عرشه، ومداد كلماته"
    private const val SALAT_SHORT = "اللهم صل وسلم على نبينا محمد"

    val morning: List<AdhkarItem> = listOf(
        AdhkarItem("kursi", kursi, 1),
        AdhkarItem("ikhlas", ikhlas, 3),
        AdhkarItem("falaq", falaq, 3),
        AdhkarItem("nas", nas, 3),
        AdhkarItem("m_mulk", "أصبحنا وأصبح الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير. " +
            "رب أسألك خير ما في هذا اليوم وخير ما بعده، وأعوذ بك من شر ما في هذا اليوم وشر ما بعده. " +
            "رب أعوذ بك من الكسل وسوء الكبر، رب أعوذ بك من عذاب في النار وعذاب في القبر", 1),
        AdhkarItem("m_bika", "اللهم بك أصبحنا، وبك أمسينا، وبك نحيا، وبك نموت، وإليك النشور", 1),
        AdhkarItem("sayyid", SAYYID_ISTIGHFAR, 1, "سيد الاستغفار"),
        AdhkarItem("m_ushhiduk", "اللهم إني أصبحت أشهدك، وأشهد حملة عرشك، وملائكتك، وجميع خلقك، أنك أنت الله لا إله إلا أنت وحدك لا شريك لك، وأن محمدا عبدك ورسولك", 4),
        AdhkarItem("m_nima", "اللهم ما أصبح بي من نعمة أو بأحد من خلقك فمنك وحدك لا شريك لك، فلك الحمد ولك الشكر", 1),
        AdhkarItem("afini", AFINI, 3),
        AdhkarItem("hasbiya", HASBIYA, 7),
        AdhkarItem("afw", AFW, 1),
        AdhkarItem("alim", ALIM_AL_GHAYB, 1),
        AdhkarItem("bismillah", BISMILLAH_LA_YADURR, 3),
        AdhkarItem("raditu", RADITU, 3),
        AdhkarItem("yahayy", YA_HAYY, 1),
        AdhkarItem("m_khayr", "أصبحنا وأصبح الملك لله رب العالمين، اللهم إني أسألك خير هذا اليوم: فتحه، ونصره، ونوره، وبركته، وهداه، وأعوذ بك من شر ما فيه وشر ما بعده", 1),
        AdhkarItem("m_fitra", "أصبحنا على فطرة الإسلام، وعلى كلمة الإخلاص، وعلى دين نبينا محمد صلى الله عليه وسلم، وعلى ملة أبينا إبراهيم، حنيفا مسلما، وما كان من المشركين", 1),
        AdhkarItem("subhan100", SUBHAN_BIHAMDIHI, 100),
        AdhkarItem("m_tahlil100", TAHLIL, 100),
        AdhkarItem("m_adad", SUBHAN_ADAD, 3),
        AdhkarItem("m_ilm", "اللهم إني أسألك علما نافعا، ورزقا طيبا، وعملا متقبلا", 1),
        AdhkarItem("m_istighfar", "أستغفر الله وأتوب إليه", 100),
        AdhkarItem("salat10", SALAT_SHORT, 10),
    )

    val evening: List<AdhkarItem> = listOf(
        AdhkarItem("kursi", kursi, 1),
        AdhkarItem("ikhlas", ikhlas, 3),
        AdhkarItem("falaq", falaq, 3),
        AdhkarItem("nas", nas, 3),
        AdhkarItem("e_mulk", "أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير. " +
            "رب أسألك خير ما في هذه الليلة وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة وشر ما بعدها. " +
            "رب أعوذ بك من الكسل وسوء الكبر، رب أعوذ بك من عذاب في النار وعذاب في القبر", 1),
        AdhkarItem("e_bika", "اللهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير", 1),
        AdhkarItem("sayyid", SAYYID_ISTIGHFAR, 1, "سيد الاستغفار"),
        AdhkarItem("e_ushhiduk", "اللهم إني أمسيت أشهدك، وأشهد حملة عرشك، وملائكتك، وجميع خلقك، أنك أنت الله لا إله إلا أنت وحدك لا شريك لك، وأن محمدا عبدك ورسولك", 4),
        AdhkarItem("e_nima", "اللهم ما أمسى بي من نعمة أو بأحد من خلقك فمنك وحدك لا شريك لك، فلك الحمد ولك الشكر", 1),
        AdhkarItem("afini", AFINI, 3),
        AdhkarItem("hasbiya", HASBIYA, 7),
        AdhkarItem("afw", AFW, 1),
        AdhkarItem("alim", ALIM_AL_GHAYB, 1),
        AdhkarItem("bismillah", BISMILLAH_LA_YADURR, 3),
        AdhkarItem("raditu", RADITU, 3),
        AdhkarItem("yahayy", YA_HAYY, 1),
        AdhkarItem("e_khayr", "أمسينا وأمسى الملك لله رب العالمين، اللهم إني أسألك خير هذه الليلة: فتحها، ونصرها، ونورها، وبركتها، وهداها، وأعوذ بك من شر ما فيها وشر ما بعدها", 1),
        AdhkarItem("e_fitra", "أمسينا على فطرة الإسلام، وعلى كلمة الإخلاص، وعلى دين نبينا محمد صلى الله عليه وسلم، وعلى ملة أبينا إبراهيم، حنيفا مسلما، وما كان من المشركين", 1),
        AdhkarItem("subhan100", SUBHAN_BIHAMDIHI, 100),
        AdhkarItem("e_tahlil10", TAHLIL, 10, "أو مرة واحدة عند الكسل"),
        AdhkarItem("e_kalimat", "أعوذ بكلمات الله التامات من شر ما خلق", 3),
        AdhkarItem("salat10", SALAT_SHORT, 10),
    )

    fun session(kind: AdhkarSessionKind): List<AdhkarItem> = if (kind == AdhkarSessionKind.MORNING) morning else evening

    /** Built-in dhikrs of the tasbeeh counter, in display order. Keys are stored in the database. */
    val counter: List<BuiltInDhikr> = listOf(
        BuiltInDhikr("astaghfirullah", "أستغفر الله"),
        BuiltInDhikr("astaghfirullah_azim", "أستغفر الله العظيم وأتوب إليه"),
        BuiltInDhikr(
            "salat_ibrahimiya",
            "اللهم صل على محمد وعلى آل محمد، كما صليت على إبراهيم وعلى آل إبراهيم، إنك حميد مجيد. " +
                "اللهم بارك على محمد وعلى آل محمد، كما باركت على إبراهيم وعلى آل إبراهيم، إنك حميد مجيد",
        ),
        BuiltInDhikr("subhanallah", "سبحان الله"),
        BuiltInDhikr("alhamdulillah", "الحمد لله"),
        BuiltInDhikr("la_ilaha_illallah", "لا إله إلا الله"),
        BuiltInDhikr("allahu_akbar", "الله أكبر"),
        BuiltInDhikr("baqiyat", "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر"),
        BuiltInDhikr("subhan_bihamdihi_azim", "سبحان الله وبحمده، سبحان الله العظيم"),
        BuiltInDhikr("hawqala", "لا حول ولا قوة إلا بالله"),
        BuiltInDhikr("tahlil", TAHLIL),
        BuiltInDhikr("subhan_adad", SUBHAN_ADAD),
        BuiltInDhikr("salat_short", SALAT_SHORT),
        BuiltInDhikr("dhun_nun", "لا إله إلا أنت سبحانك إني كنت من الظالمين"),
        BuiltInDhikr("hasbi", "حسبي الله ونعم الوكيل"),
        BuiltInDhikr("rabbighfirli", "رب اغفر لي وتب علي، إنك أنت التواب الرحيم"),
    )

    private val counterByKey = counter.associateBy { it.key }
    fun counterText(key: String): String? = counterByKey[key]?.text
}
