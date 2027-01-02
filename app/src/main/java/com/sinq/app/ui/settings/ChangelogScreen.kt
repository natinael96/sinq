package com.sinq.app.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.data.TourRepository
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont

/** One release, carrying both languages; the screen picks by [Strings.isAmharic]. */
internal data class ReleaseNote(
    val version: String,
    val title: String,
    val titleAm: String,
    val changes: List<String>,
    val changesAm: List<String>,
)

internal val releaseHistory = listOf(
    ReleaseNote(
        version = "1.15.2",
        title = "Widgets Always in Amharic",
        titleAm = "ዊጀቶች ሁልጊዜ በአማርኛ",
        changes = listOf("The home screen widgets are in Amharic, whatever language the app is in."),
        changesAm = listOf("የመነሻ ገጽ ዊጀቶች በእንግሊዝኛውም መተግበሪያ በአማርኛ ናቸው።"),
    ),
    ReleaseNote(
        version = "1.15.1",
        title = "What's New, and the Hours in Amharic",
        titleAm = "ምን አዲስ ነገር አለ",
        changes = listOf(
            "The hours of prayer are always named in Amharic.",
            "After an update, a new page shows what has come since 1.10.",
        ),
        changesAm = listOf(
            "የጸሎት ሰዓታት ስሞች በእንግሊዝኛውም መተግበሪያ በአማርኛ ይጻፋሉ።",
            "ከዝማኔ በኋላ የሚከፈት አዲስ ገጽ ከ፩.፲ ጀምሮ የመጣውን ያሳያል።",
        ),
    ),
    ReleaseNote(
        version = "1.15.0",
        title = "New Home Screen Widgets",
        titleAm = "አዳዲስ ዊጀቶች",
        changes = listOf(
            "The four home screen widgets are redrawn: ivory cards, green when your phone is dark.",
            "The prayer clock shows this hour's prayer and the next, with the sun and the moon on their way.",
            "Choose how the widgets look under Settings, Widgets.",
        ),
        changesAm = listOf(
            "አራቱም የመነሻ ገጽ ዊጀቶች በአዲስ መልክ ቀርበዋል፤ ካርዶቹ ነጭ፣ ስልኩ ጨለማ ሲሆን ደግሞ አረንጓዴ ይሆናሉ።",
            "የጸሎት ሰዓት የአሁኑንና ቀጣዩን ጸሎት፣ ከፀሐይና ከጨረቃ ጉዞ ጋር ያሳያል።",
            "የዊጀቶቹን መልክ ከቅንብሮች፣ ዊጀቶች ውስጥ ይምረጡ።",
        ),
    ),
    ReleaseNote(
        version = "1.14.0",
        title = "The Prayer Rope in Your Pocket",
        titleAm = "መቁጠሪያው በኪስዎ",
        changes = listOf(
            "Prayer rope: turn on the volume buttons at the top of the page to count with them, even with the screen off.",
            "Prayer rope: turn the vibration at each knot on or off.",
            "The year map on the Journey opens with today in view.",
            "Your own reading plan can be changed or deleted while another plan with the same books is being read.",
            "Screen readers now read the prayer on the prayer rope, and name the buttons and times correctly.",
        ),
        changesAm = listOf(
            "መቁጠሪያ፦ ከገጹ ላይኛው ክፍል የድምፅ ቁልፎችን ሲያበሩ በእነርሱ መቁጠር ይችላሉ፤ ስክሪኑ ቢጠፋም ይቆጥራል።",
            "መቁጠሪያ፦ በየቋጠሮው ያለውን ንዝረት ማብራት ወይም ማጥፋት ይችላሉ።",
            "በጉዞ ገጽ ላይ ያለው የዓመቱ ካርታ ሲከፈት ዛሬን ያሳያል።",
            "ተመሳሳይ መጻሕፍት ያሉት ሌላ ንባብ እያነበቡም የራስዎን ንባብ ማስተካከል ወይም መሰረዝ ይችላሉ።",
            "የስክሪን አንባቢ የመቁጠሪያውን ጸሎት ያነባል፤ አዝራሮቹንና ሰዓቱንም በትክክል ይናገራል።",
        ),
    ),
    ReleaseNote(
        version = "1.13.0",
        title = "A Prayer Rope and Two New Pages",
        titleAm = "መቁጠሪያና ሁለት አዳዲስ ገጾች",
        changes = listOf(
            "Prayer rope: tap the date at the top of Home three times quickly to open it.",
            "Evening review: close the day with four short parts, each with a psalm. Your notes stay on this phone and are kept only until the next day. Open it from the Journey.",
            "Preparing for Holy Communion: the steps before and after, with their prayers, arranged the way you need. Open it from the Journey.",
            "Your own reading plan: choose the books, the time and the name, or change a plan you are already reading. What you have read is kept.",
            "The map of the books shows whole names, and a gold line for what you have read.",
            "The bar at the foot of a reading shows only your place.",
            "In the Liturgy, the priest, the deacon and the people are always named in Amharic.",
        ),
        changesAm = listOf(
            "መቁጠሪያ፦ በቤት ገጽ ላይ ያለውን ቀን ሦስት ጊዜ በፍጥነት ሲነኩ ይከፈታል።",
            "የዕለቱ ምርመራ፦ ቀኑን በአራት አጫጭር ክፍሎችና በመዝሙር ይዝጉ። ማስታወሻዎ በዚህ ስልክ ብቻ ነው፤ እስከ ነገ ብቻ ይቆያል። ከጉዞ ገጽ ይከፈታል።",
            "የቅዱስ ቍርባን ዝግጅት፦ ከመቀበል በፊትና በኋላ ያለው መንገድ ከጸሎቶቹ ጋር፤ እንደሚያስፈልግዎ ያስተካክሉት። ከጉዞ ገጽ ይከፈታል።",
            "የራስዎ ንባብ፦ መጻሕፍቱን፣ ጊዜውንና ስሙን ይምረጡ፤ ወይም የጀመሩትን ንባብ ያስተካክሉ። ያነበቡት እንዳለ ይቀራል።",
            "የመጻሕፍቱ ካርታ ሙሉ ስሞችን ያሳያል፤ የተነበበውም በወርቃማ መስመር ይታያል።",
            "በንባብ ገጾች ግርጌ ያለው አሞሌ ያሉበትን ቦታ ብቻ ያሳያል።",
            "በቅዳሴ ካህን፣ ዲያቆንና ሕዝብ ምንጊዜም በአማርኛ ይጻፋሉ።",
        ),
    ),
    ReleaseNote(
        version = "1.12.0",
        title = "A New Home Page",
        titleAm = "አዲስ የቤት ገጽ",
        changes = listOf(
            "On Home the prayer for now is larger, the readings and today share one card, and the saying of the Fathers is easier to read.",
            "On the bottom bar the candle flame stands above the page you are on.",
            "The Journey opens on the yearly map, above today's list. The month is one tap away.",
            "Choose the time of a reminder by carrying a flame along the day, from dawn into the night.",
        ),
        changesAm = listOf(
            "በቤት ገጽ የሰዓቱ ጸሎት ጎልቶ ይታያል፤ የዕለቱ ግጻዌና ዛሬ በአንድ ካርድ ሆነዋል፤ የአበው ምክርም ለማንበብ ቀሏል።",
            "ከታች ባለው አሞሌ የሻማው ነበልባል ካሉበት ገጽ በላይ ይቆማል።",
            "ጉዞ ሲከፈት የዓመቱን ሰንጠረዥ ከዛሬው ዝርዝር በላይ ያሳያል፤ ወሩን በአንድ ንክኪ ያገኛሉ።",
            "የማስታወሻን ሰዓት ነበልባሉን ከንጋት እስከ ሌሊት ባለው የቀኑ መስመር ላይ በማንቀሳቀስ ይመርጣሉ።",
        ),
    ),
    ReleaseNote(
        version = "1.11.0",
        title = "A New Look for Every Page",
        titleAm = "አዲስ መልክ ለሁሉም ገጾች",
        changes = listOf(
            "Every reader — the Bible, the Psalter, the Synaxarium, Mahlet, the Liturgy and the Church books — now works the same way: the bars step aside while you read, and Contents is in the middle of the bar.",
            "The day’s readings, Scriptures, the shelves, the year calculator, fasts, search and My marks have new, simpler pages.",
            "Reminders: one line for each, one way to choose a time, and a line at the top when your phone is blocking them. Every reminder says when it rings next.",
            "The new reminder for the eve of a fast is off until you turn it on.",
            "The hours: choose several psalms at once, see how long the prayer takes, and undo a reset.",
            "The Journey shows the month and the year, with Ethiopian month names, and the hours are ticked in one place.",
            "The journal is a plain page with a strip of days, search and types. Deleting a note can be undone.",
            "Tithe, vows, penance, the prayer list and habits are shorter, and most deletions can be undone.",
            "Sharing: three looks, and a long passage becomes two pictures.",
            "“Report a mistake” in every reader writes an email with the place already filled in.",
            "Help is now short questions that lead to the right page.",
            "The opening page is shown in full once a day.",
        ),
        changesAm = listOf(
            "ሁሉም የንባብ ገጾች — መጽሐፍ ቅዱስ፣ መዝሙረ ዳዊት፣ ስንክሳር፣ ማኅሌት፣ ቅዳሴና ሌሎች መጻሕፍት — አንድ ዓይነት ሆነዋል፦ ሲያነቡ አሞሌዎቹ ይሰወራሉ፤ ይዘቱም በታችኛው አሞሌ መሐል ላይ ነው።",
            "ግጻዌ፣ ቅዱሳት መጻሕፍት፣ መደርደሪያዎቹ፣ ባሕረ ሐሳብ፣ አጽዋማት፣ ፍለጋና ምልክቶቼ አዲስና ቀለል ያሉ ገጾች አግኝተዋል።",
            "ማንቂያዎች፦ ለእያንዳንዱ አንድ መስመር፣ ሰዓት ለመምረጥ አንድ መንገድ፣ ስልኩ ሲከለክልም ከላይ ማሳሰቢያ። እያንዳንዱ ቀጥሎ የሚደውልበትን ጊዜ ይናገራል።",
            "የጾም ዋዜማ ማስታወሻ ተጨምሯል፤ እስኪያበሩት ድረስ ጠፍቷል።",
            "ሰዓታት፦ ብዙ መዝሙራትን በአንድ ጊዜ ይምረጡ፤ ጸሎቱ የሚወስደውን ጊዜ ይመልከቱ፤ ወደ ነበረበት መመለስንም መሻር ይችላሉ።",
            "ጉዞ ወሩንና ዓመቱን በኢትዮጵያ ወራት ስም ያሳያል፤ ሰዓታቱም በአንድ ቦታ ይመዘገባሉ።",
            "ማስታወሻ የቀናት መስመር፣ ፍለጋና ዓይነቶች ያሉት ግልጽ ገጽ ሆኗል። የተሰረዘ ማስታወሻ መመለስ ይቻላል።",
            "አስራት፣ ስዕለት፣ ቀኖና፣ የጸሎት መዝገብና ልማዶች አጥረዋል፤ አብዛኛው ስረዛም ሊመለስ ይችላል።",
            "ማጋራት፦ ሦስት መልኮች፤ ረጅም ጥቅስ በሁለት ሥዕል ይወጣል።",
            "በእያንዳንዱ የንባብ ገጽ ያለው “ስህተት ያሳውቁ” ቦታው የተሞላበት ኢሜይል ያዘጋጃል።",
            "መመሪያው አጫጭር ጥያቄዎች ሆኗል፤ ወደ ትክክለኛው ገጽም ይወስድዎታል።",
            "የመክፈቻው ገጽ በሙሉ የሚታየው በቀን አንድ ጊዜ ነው።",
        ),
    ),
    ReleaseNote(
        version = "1.10.1",
        title = "The Synaxarium and the Liturgy, read line by line",
        titleAm = "በየመስመሩ ተነብበው የታረሙ ስንክሳርና ቅዳሴ",
        changes = listOf(
            "The Synaxarium: all thirteen months were read line by line in Amharic and Ge’ez, and several thousand misprints are corrected.",
            "The last repeated hymns are gone, and hymns that had run into the text stand apart again.",
            "The Liturgy: every line was read in both languages, and its misprints are corrected.",
        ),
        changesAm = listOf(
            "ስንክሳር፦ ዐሥራ ሦስቱም ወራት በአማርኛና በግእዝ በየመስመሩ ተነብበው በሺህ የሚቈጠሩ የኅትመት ስሕተቶች ታርመዋል።",
            "ተደግመው የነበሩ አርኬዎች ወጥተዋል፤ ከንባቡ ጋር ተቀላቅለው የነበሩ አርኬዎችም ተለይተዋል።",
            "መጽሐፈ ቅዳሴ፦ እያንዳንዱ መስመር በሁለቱም ቋንቋ ተነብቦ የኅትመት ስሕተቶቹ ታርመዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.10.0",
        title = "The Liturgy, a corrected Synaxarium, faster search",
        titleAm = "መጽሐፈ ቅዳሴ፣ የታረመ ስንክሳርና ፈጣን ፍለጋ",
        changes = listOf(
            "The book of the Liturgy (Kidase) in Amharic and Ge’ez, opened from Books or from the day’s readings.",
            "The Synaxarium: Amharic and Ge’ez are no longer mixed, repeated hymns are gone, and hundreds of misprints are corrected.",
            "Mahlet: one page for each feast, with a choice wherever the book gives two.",
            "Home is shorter: Mahlet and the Bible are opened from Books.",
            "“Reminders not working?” checks your phone’s settings and can ring a test alarm.",
            "Search answers as you type, finds every match, and opens at the verse. Type “ማቴ 5 3” to go straight there.",
            "Search results for the Bible, the Synaxarium and the prayer hours now open as they should.",
            "Eleven more reading plans, from the four Gospels in 30 days to the whole Bible in two years.",
            "The day’s readings: one switch for the services, and a couple of lines of each reading.",
            "The reading plan has one button that opens what to read next.",
            "Praises of Mary leads on to Yiwedsewa Melaekt and your prayer list.",
            "The Fathers’ commentary keeps you signed in.",
            "Cards and buttons no longer have borders, and text is no longer stretched to both edges.",
        ),
        changesAm = listOf(
            "መጽሐፈ ቅዳሴ በአማርኛና በግእዝ፤ ከመጻሕፍት ወይም ከዕለቱ ግጻዌ ይከፈታል።",
            "ስንክሳር፦ አማርኛውና ግእዙ አይቀላቀሉም፤ የተደጋገሙ አርኬዎች ወጥተዋል፤ በመቶ የሚቆጠሩ የፊደል ስሕተቶች ታርመዋል።",
            "ማኅሌት፦ ለእያንዳንዱ በዓል አንድ ገጽ፤ መጽሐፉ “ወይም” በሚልበት ቦታ ምርጫ አለው።",
            "ቤት አጥሯል፤ ሥርዓተ ማኅሌትና መጽሐፍ ቅዱስ ከመጻሕፍት ይከፈታሉ።",
            "“ማስታወሻ አይሰራም?” የስልክዎን ቅንብር ያያል፤ የሙከራ ደወልም ይደውላል።",
            "ፍለጋ እየጻፉ ሳሉ ወዲያውኑ ይመልሳል፤ ሁሉንም ያገኛል፤ በቁጥሩ ላይ ይከፍታል። “ማቴ 5 3” ብለው ቢጽፉ በቀጥታ ይወስድዎታል።",
            "የመጽሐፍ ቅዱስ፣ የስንክሳርና የሰዓታት የፍለጋ ውጤቶች አሁን በትክክል ይከፈታሉ።",
            "ዐሥራ አንድ ተጨማሪ የንባብ ዕቅዶች፦ ከአራቱ ወንጌላት በ፴ ቀን እስከ መጽሐፍ ቅዱስ በሙሉ በሁለት ዓመት።",
            "ግጻዌ፦ ነግህን፣ ቅዳሴንና ሠርክን መቀያየሪያ፣ ከእያንዳንዱ ምንባብም ጥቂት መስመሮች።",
            "የንባብ ገጹ ቀጥሎ የሚነበበውን የሚከፍት አንድ አዝራር አለው።",
            "ውዳሴ ማርያም ሲያበቃ ወደ ይዌድስዋ መላእክትና ወደ ጸሎት መዝገብዎ ይመራል።",
            "የአበው ትርጓሜ ገጽ መግቢያዎን ያስታውሳል።",
            "በካርዶችና በአዝራሮች ዙሪያ የነበረው መስመር ተወግዷል፤ ጽሑፍም ወደ ሁለቱም ጠርዝ አይለጠጥም።",
        ),
    ),
    ReleaseNote(
        version = "1.9.2",
        title = "Softer Books and Settings",
        titleAm = "ቀለል ያሉ የመጻሕፍትና የቅንብሮች ገጾች",
        changes = listOf(
            "The cards in Books and Settings no longer have borders, the same as Home.",
        ),
        changesAm = listOf(
            "በመጻሕፍትና በቅንብሮች ገጾች ላይ ያሉ ካርዶች ዙሪያ የነበረው መስመር እንደ መነሻ ገጹ ተወግዷል።",
        ),
    ),
    ReleaseNote(
        version = "1.9.1",
        title = "A Lighter Home",
        titleAm = "ቀለል ያለ የመነሻ ገጽ",
        changes = listOf(
            "The cards and buttons on Home no longer have borders.",
        ),
        changesAm = listOf(
            "በመነሻ ገጽ ላይ ያሉ ካርዶችና አዝራሮች ዙሪያ የነበረው መስመር ተወግዷል።",
        ),
    ),
    ReleaseNote(
        version = "1.9.0",
        title = "Clearer, Steadier and Easier to Pick Up Again",
        titleAm = "ይበልጥ ግልጽ፣ የተረጋጋ እና ከቆሙበት የሚቀጥል",
        changes = listOf(
            "The Bible, the Psalter and the Church books open where you left them, and Scriptures has a Continue card.",
            "Every reader has one language menu, and the Bible, Psalter and Wudase Maryam remember your choice.",
            "Checklist reminders ring for the right task, stop when it is done or deleted, and come back after a restart.",
            "The daily saying changes Father every day, turns back to days you missed, and shares as an image.",
            "The Journey heatmap's month names now stand over their own weeks.",
            "Clearer colours in every theme, larger touch areas, and no imitation bold or slant on Ethiopic letters.",
            "The opening is shorter and the candle settles after a few seconds.",
            "Fasting is in the Library, the prayer list is in Journey, and Scriptures explains the 81-book canon.",
        ),
        changesAm = listOf(
            "መጽሐፍ ቅዱስ፣ መዝሙረ ዳዊትና የቤተክርስቲያን መጻሕፍት ካቆሙበት ይከፈታሉ፤ በቅዱሳት መጻሕፍት ገጽም የመቀጠያ ካርድ ተጨምሯል።",
            "ሁሉም የንባብ ገጾች አንድ ዓይነት የቋንቋ ምርጫ አላቸው፤ መጽሐፍ ቅዱስ፣ መዝሙረ ዳዊትና ውዳሴ ማርያም ምርጫዎን ያስታውሳሉ።",
            "የተግባር ማስታወሻዎች ለትክክለኛው ተግባር ይደውላሉ፤ ሲጠናቀቅ ወይም ሲሰረዝ ይቆማሉ፤ ስልኩ ሲነሣም ይመለሳሉ።",
            "የዕለቱ የአበው ምክር በየቀኑ ከተለያየ አባት ይቀርባል፤ ያለፉትን ቀናት ምክር መመልከትና በምስል ማጋራትም ይቻላል።",
            "በጉዞ ገጽ ላይ የወራት ስሞች ከየራሳቸው ሳምንታት በላይ ተስተካክለው ተቀምጠዋል።",
            "በሁሉም ገጽታዎች ላይ ቀለማት ይበልጥ ግልጽ ሆነዋል፤ የሚነኩ ቦታዎችም ሰፍተዋል።",
            "መክፈቻው አጭር ሆኗል፤ ሻማውም ከጥቂት ሰከንዶች በኋላ ይረጋጋል።",
            "አጽዋማት በመጻሕፍት ክፍል፣ የጸሎት መዝገብ በጉዞ ገጽ ተጨምረዋል፤ የ፹፩ዱ መጻሕፍት ቀኖናም ተብራርቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.9",
        title = "93-Book EOTC Bible Corpus, Fluid Home Layout, and Corpus Cleanup",
        titleAm = "፺፫ቱ የቅዱሳት መጻሕፍት ቀኖና፣ ተለዋዋጭ የመነሻ ገጽ እና የጽሑፍ እርማት",
        changes = listOf(
            "Rebuilt Amharic (am-1980) and Ge'ez (gez) Bible editions with all 93 EOTC canonical books, 150-chapter LXX Psalters, and runtime CorpusIndexer search indexing.",
            "Switched Home to a fluid vertical scroll layout without fixed height ceilings, fixed GitsaweCard wrapping, and expanded Home shortcuts to a 2×2 grid with Mahlet and Scripture.",
            "Cleaned OCR split words, stray punctuation, jumped verse boundaries, and inline cross-references across Bible and Sinksar corpora.",
        ),
        changesAm = listOf(
            "የአማርኛ እና የግእዝ መጽሐፍ ቅዱስ እትሞች በ፺፫ቱ የቤተክርስቲያን ቀኖና እና በ፻፶ መዝሙራተ ዳዊት ሙሉ በሙሉ ታድሰዋል።",
            "የመነሻ ገጹ በማንኛውም የፊደል መጠን እንዳይቆረጥ በተለዋዋጭ የቁመት ቅርጽ ተዘጋጅቶ የማኅሌትና የመጽሐፍ ቅዱስ ፈጣን መግቢያዎች ተጨምረዋል።",
            "በመጽሐፍ ቅዱስና በስንክሳር ጽሑፎች ውስጥ የነበሩ የተቆራረጡ ቃላት፣ የቁጥርና የሥርዓተ ነጥብ መዝለል ችግሮች ታርመዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.8",
        title = "Sunday Canticles Liturgical Redesign, Typographic Corrections, and Adaptive Card Layouts",
        titleAm = "የሰንበት የነቢያት ጸሎት ማደሻ፣ የጽሑፍ እርማቶች እና ተስማሚ የካርድ ቅርጾች",
        changes = listOf(
            "Elevated Sunday Canticles (ጸሎተ ነቢያት) with Ge'ez numeral badges (፩–፳), dual-line liturgical titles with scripture references, hairline dividers, and an elevated return card.",
            "Corrected textual layout, split words, punctuation, and standardized chapter titles in Tselote Nebiyat across Amharic and Ge'ez editions.",
            "Adaptive ReadingCard: responsive wrapContentHeight with heightIn, 1.3x font scale capping, unified Ethiopic serif font, and automatic layout stacking for small screens (<360dp) or large text.",
            "Luminous candle flame palette: switched flame body, core, and glow rendering to emissive gold-orange-amber gradients so candles stay bright and radiant in both Light and Dark modes.",
            "Hardened card responsiveness across Mahlet chant orders, Reading study reflections, manuscript share preview, and scripture codex lists.",
        ),
        changesAm = listOf(
            "የሰንበት የነቢያት ጸሎት በግእዝ ቁጥሮች (፩–፳)፣ የመጻሕፍት ጥቅስ ማብራሪያ፣ ስስ ከፋይ መስመሮች እና ባማረ ሥርዓተ ቤተክርስቲያን ገጽታ ታድሷል።",
            "በጸሎተ ነቢያት ውስጥ የነበሩ የተቆራረጡ ቃላት፣ የክፍተቶችና ሥርዓተ ነጥብ ችግሮች ታርመው ምዕራፎች በግእዝ ቁጥሮች ተስተካክለዋል።",
            "የንባብ ካርዱ በማንኛውም የስክሪን ስፋትና የፊደል መጠን ላይ እንዳይቆረጥ ተጣጥሞ እንዲታይ ተደርጓል።",
            "በቀንም ሆነ በጨለማ ገጽታ ላይ የሻማው ነበልባል ደምቆና በርቶ እንዲታይ የቀለማት አወቃቀሩ ተሻሽሏል።",
            "በማኅሌት፣ በንባብ ማስታወሻዎች፣ በብራና ካርድ ማጋሪያ እና በመጻሕፍት መደርደሪያ ካርዶች ላይ የነበሩ የይዘት መቆረጥ ችግሮች ተፈትተዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.7",
        title = "Books Candle Reading Card, Floating Bottom Bar Cradle Polish, and Update Check Fix",
        titleAm = "የንባብ ካርድ በሻማ ሂደት ጠቋሚ፣ የተጣራ የታችኛው መቃኛ እና የቀጥታ ማዘመኛ ማስተካከያ",
        changes = listOf(
            "Redesigned the 'continue reading' card with an authentic animated candle flame progress indicator, 1dp/2dp gold track, and accessibility-merged action states.",
            "Sunk the candle flame base 2.5dp inside a deeper 13dp notch cradle, tightened icon gaps, and made container backgrounds transparent so content scrolls behind.",
            "Configured update checks to run on every app resume with session-scoped dismissals.",
        ),
        changesAm = listOf(
            "በመጻሕፍት ገጽ አናት ላይ የሚገኘውን የንባብ ካርድ በሻማ ነበልባል እና በወርቃማ መስመር በሚያሳይ ውብ የንባብ ሂደት ጠቋሚ አደስን።",
            "የሻማው መሠረት በታችኛው መቃኛ ጎድጓዳ ስንጥቅ ውስጥ 2.5dp ገባ ብሎ እንዲቀመጥ ተደርጎ፣ ይዘቱ ከመቃኛው ጀርባ እንዲንሸራተት ተስተካክሏል።",
            "መተግበሪያው በተከፈተ ቁጥር አዳዲስ ስሪቶች መኖራቸውን በቅጽበት እንዲያጣራ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.6",
        title = "Notched Bottom Bar Redesign, Organic Candle Flame Indicator, and Scoped Tab Swiping",
        titleAm = "የተቀረጸ የታችኛው መቃኛ፣ የሻማ ነበልባል ጠቋሚ እና የተስተካከለ የገጾች ማንሸራተቻ",
        changes = listOf(
            "Designed a realistic, animated 5-layer candle flame active indicator with multi-frequency organic flicker, travel lean, and damped spring upright settling.",
            "Crafted a custom NotchedBarShape with smooth cubic bezier eased shoulders sliding behind the active tab.",
            "Re-enabled horizontal gesture swipe navigation across all four tabs with scoped touch isolation on the Journey year heatmap.",
            "Polished active tab states with subtle warm flame illumination, spring scale pops, and smooth icon crossfades.",
        ),
        changesAm = listOf(
            "በ5 ንብርብሮች የተዋቀረ፣ በተፈጥሯዊ የሞገድ እንቅስቃሴ የሚወዛወዝ እና ሲንሸራተት ዘንበል የሚል ውብ የሻማ ነበልባል ጠቋሚ ተዘጋጅቷል።",
            "በመረጡት ገጽ ሥር በተቀላጠፈ መልኩ የሚንሸራተት ማራኪ የተቀረጸ የታችኛው መቃኛ ቅርጽ (NotchedBarShape) ተካቷል።",
            "በመነሻ፣ በጉዞ፣ በመጻሕፍት እና በማስተካከያ ገጾች መካከል በእጅ በማንሸራተት መዘዋወር እንዲቻል ተደርጎ በጉዞ ሰሌዳ ላይ ያለውን ዳሰሳ ለይቶ እንዲያውቅ ተስተካክሏል።",
            "የነቃው ገጽ ምልክት በሻማው ብርሃን በለስላሳ ሁኔታ ደምቆ እንዲበራና በስሱ ተስቦ እንዲገባ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.5",
        title = "Ge'ez Scripture Reader, Cleaned Monastic Sayings, Mahlet Polish, and Dense Book Cards",
        titleAm = "የግእዝ መጽሐፍ ቅዱስ ንባብ፣ የበረሃ አባቶች ምክር እርማት፣ የማኅሌት ማስተካከያ እና የተመጠኑ የመጻሕፍት ካርዶች",
        changes = listOf(
            "Replaced the scripture translation toggle with an elegant, subtle dropdown menu showing all available translation and parallel modes.",
            "Expanded Mahlete Tsige chant matching across all 5 stanza lines with seamless Segokwaw Dengel sister-hymn cross-linking.",
            "Enabled direct language toggling when viewing or opening Misbak lectionary passages, falling back automatically to the Amharic Psalter translation.",
            "Enabled Ge'ez and side-by-side Amharic-Ge'ez parallel reading across all 66 canonical books in the Scripture reader.",
            "Unified prayer journey heatmap legends with localized ladder labels, fasting markers, high-contrast today beacons, and full prayer indicators.",
            "Restored authentic liturgical formatting in Mahlete Tsige and Segokwaw Dengel, eliminating duplicate stanza numbering.",
            "Sanitized the Desert Fathers corpus, stripping scanned page headers, footnote intrusions, and OCR artifacts.",
            "Pinned today's Mahlet order card directly to the top of the Mahlet screen, eliminating the need to scroll.",
            "Compressed Church Books cards into a sleek, refined profile while preserving full prominence for the daily reading hero card.",
        ),
        changesAm = listOf(
            "በመጽሐፍ ቅዱስ ንባብ ላይ የነበረው የትርጉም መቀያየሪያ ይበልጥ በረቀቀና ምቹ በሆነ ተቆልቋይ ዝርዝር (Dropdown) ተተክቷል።",
            "ማኅሌተ ጽጌን ከዜማ መጻሕፍት ጋር የማስተሳሰር ሂደቱ በሙሉ አምስቱ ስንኞች ላይ እንዲሠራ ተደርጎ ከሰቆቃወ ድንግል ጋር ተጣጥሟል።",
            "በግጻዌ ውስጥ ምስባክ ሲከፈት ቋንቋን በቀላሉ በግእዝና በአማርኛ መቀያየር እንዲቻል ተደርጓል።",
            "በመጽሐፍ ቅዱስ ንባብ ላይ በሁሉም 66ቱ መጻሕፍት የግእዝ እንዲሁም የአማርኛና የግእዝ ትይዩ ንባብ ተካቷል።",
            "የጸሎት ጉዞ ሰሌዳ መመሪያዎች በሙሉ በአማርኛና በእንግሊዝኛ ተስተካክለው የጾም፣ የዛሬ እና የሙሉ ጸሎት ምልክቶች ተሟልተዋል።",
            "በማኅሌተ ጽጌ እና በሰቆቃወ ድንግል ላይ የነበረው የቁጥር ድግግሞሽ ተስተካክሎ ትክክለኛ የሥርዓተ ዜማ አከፋፈል ተይዟል።",
            "በበረሃ አባቶች ምክርና በዕለታዊ ጥቅሶች ውስጥ የነበሩ የኦሲአር የቁምፊ ስህተቶችና የተቆራረጡ የግርጌ ማስታወሻዎች ጸድተዋል።",
            "በማኅሌት ገጽ ላይ የዛሬው በዓል ካርድ ወዲያውኑ ከላይ እንዲታይ ተደርጓል፤ ወደ ታች ማሸብለል አያስፈልግም።",
            "በመጻሕፍት ገጽ ላይ ያሉ ካርዶች ይበልጥ ተመጥነው እንዲታዩ ተደርጓል፤ የዕለት ንባብ ካርዱ ግን በጉልህነቱ እንደቀጠለ ነው።",
        ),
    ),
    ReleaseNote(
        version = "1.8.4",
        title = "English Synaxarium, Direct Gitsawe Rollover, Desert Fathers Hub, and App Size Optimization",
        titleAm = "የእንግሊዝኛ ስንክሳር፣ የቀጥታ የነገ ግጻዌ ዳሰሳ፣ የበረሃ አባቶች ምክር ማዕከል እና የመተግበሪያ መጠን ቅነሳ",
        changes = listOf(
            "Added full English Synaxarium translations across all 13 months with bilingual and trilingual reading support.",
            "Tapping the home screen Gitsawe card during evening hours now navigates directly to tomorrow's lectionary reading.",
            "Introduced dedicated Desert Fathers Hub with per-father navigation, topic filtering, and monastic glossary.",
            "Added Segokwaw Dengel and Mahlete Tsige to the spiritual library.",
            "Optimized app footprint by ~30% (from 18 MB down to 12.7 MB) via font consolidation, on-the-fly corpus indexing, and R8 full mode.",
            "Decoupled feast banners from lectionary titles for clear reading prominence, and added high-contrast heatmap today beacons.",
        ),
        changesAm = listOf(
            "በሁሉም 13ቱ ወራት የተሟላ የእንግሊዝኛ ስንክሳር ትርጉም ተካቷል፤ በአማርኛ፣ በግእዝና በእንግሊዝኛ ጎን ለጎን ማንበብ ይቻላል።",
            "በምሽት ሰዓት የመነሻ ገጹን የግጻዌ ካርድ ሲጫኑ በቀጥታ ወደ ነገው ንባብ እንዲወስድ ተደርጓል።",
            "የበረሃ አባቶች ምክር ማዕከልን በየአባቱ፣ በርእሰ ጉዳይና በገዳማዊ ቃላት መፍቻ የተሟላ አዲስ እይታ ተዘጋጅቷል።",
            "ሰቆቃወ ድንግል እና ማኅሌተ ጽጌ በመንፈሳዊ መጻሕፍት ማዕድ ውስጥ ተካተዋል።",
            "የፊደላት ፋይሎችን በማስተካከል፣ የፍለጋ ማውጫውን በስልክ ላይ በማዘጋጀትና ኮዱን በማሳነስ የመተግበሪያውን መጠን በ30 በመቶ (ከ18 ሜባ ወደ 12.7 ሜባ) ቀንሷል።",
            "የግጻዌ ንባብ ርእሶች ጉልህ ሆነው እንዲታዩና በጸሎት ጉዞ ሰሌዳ ላይ የዛሬው ቀን በደማቁ እንዲበራ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.3",
        title = "Large-Screen Adaptive Layouts, Design System Polish, and Widget Localization",
        titleAm = "ለትላልቅ ስክሪኖች የተስተካከለ ይዘት፣ የተሟላ የመልክዕ ዲዛይን እና የመግብር ትርጉሞች",
        changes = listOf(
            "Adapted secondary and modal reading routes (Scripture list, Gitsawe lectionary, Mahlet orders, Fasting, Search, Changelog, About) with centered reading widths (840dp / 680dp) for tablets and foldables.",
            "Polished liturgical aesthetics, chapter title ornaments, and Ethiopic calendar heatmap contrast tokens.",
            "Added full English translations and preview layouts for prayer clock and daily quote home screen widgets.",
            "Zero-defect quality gate: verified 100% Android Lint compliance and test suite green.",
        ),
        changesAm = listOf(
            "የመጻሕፍት ዝርዝር፣ ግጻዌ፣ ማኅሌት፣ አጽዋማት፣ ፍለጋ እና መረጃ ገጾች በትላልቅ ስክሪኖችና ታብሌቶች ላይ ተመጣጣኝ ስፋት እንዲኖራቸው ተስተካክለዋል።",
            "የንባብ ርእሶች፣ የበረሃ አባቶች ምክር ገጽ እና የዓመታዊ ልማዶች የንፅፅር ቀለማት ይበልጥ ተውበዋል።",
            "ለስልክ መነሻ ገጽ መግብሮች (የጸሎት ሰዓት እና የዕለቱ ቃል) የተሟላ የእንግሊዝኛ ትርጉም ተካቷል።",
            "ሙሉ የጥራት ፍተሻ እና የአንድሮይድ ሊንት ምርመራ ያለምንም እንከን አልፏል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.2",
        title = "Sayings of the Desert Fathers in Books Tab, Unboxed Manuscript Hub, and Android 6.0 (API 23+) Restoration",
        titleAm = "የአበው ምክር በመጻሕፍት ክፍል፣ የተስተካከለ የበረሃ አባቶች ገጽ እና የአንድሮይድ 6.0 (API 23+) ድጋፍ",
        changes = listOf(
            "Restored Android 6.0 (API 23+) compatibility, reinstating full device support across 1,158 legacy device models on Google Play.",
            "Added dedicated Sayings of the Desert Fathers (የአበው ምክር) section to the Church Books tab.",
            "Redesigned Desert Fathers Sayings Hub with authentic unboxed manuscript layout, hairline dividers, search, and father/bookmark filter chips.",
            "Streamlined Home screen Desert Fathers card by removing the redundant 'View all' action.",
        ),
        changesAm = listOf(
            "የአንድሮይድ 6.0 (API 23+) ተኳሃኝነት እንዲመለስ ተደርጓል፤ በጉግል ፕሌይ ላይ ያሉ ከ፩ሺህ፩፻፶ በላይ የቀደሙ ስልኮች ሙሉ ድጋፍ እንዲያገኙ ተደርጓል።",
            "በመጻሕፍት ክፍል ስር ፬ተኛ ሆኖ ራሱን የቻለ የአበው ምክር (ዜና አበው) ክፍል ተካቷል።",
            "የአበው ምክር መመልከቻ ገጽ ከሳጥን በጸዳ መልኩ፣ በስስ መስመሮች (Hairline Dividers)፣ በፍለጋና በአበው ስም ማጣሪያዎች ተዘጋጅቷል።",
            "በዋናው ገጽ ላይ ባለው የአበው ምክር ካርድ ስር የነበረው 'ሁሉንም እይ' አዝራር እንዲነሳ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.1",
        title = "Custom Reading Reminders, Quiet Hours Split Card, and Reading Plan Fixes",
        titleAm = "የማንበቢያ ማስታወሻዎች ሰዓትና ድግግሞሽ ማስተካከያ፣ የጸጥታ ሰዓታት ካርድ እና የንባብ ዕቅዶች ማሻሻያ",
        changes = listOf(
            "Customizable reading reminders: configure daily frequency (1x, 2x, or 3x daily) and set custom reminder times via a dedicated time picker sheet.",
            "Extended default notification auto-dismissal retention to 4 hours.",
            "Unified Quiet Hours card with direct time range selection and dual-tab start/end picker.",
            "Fixed yearly reading plan progress tracking so readers falling behind are properly guided to their due day with catch-up options.",
            "Polished Desert Fathers card layout, removed redundant widget settings, streamlined Journey header, and resolved hymn title duplications.",
        ),
        changesAm = listOf(
            "የማንበቢያ ማስታወሻዎች ሰዓትና ድግግሞሽ ማስተካከያ፤ በዕለት ስንት ጊዜ (፩፣ ፪ ወይም ፫ ጊዜ) እንደሚደወልና ሰዓቶቹንም በሰዓት መምረጫው አማካኝነት መወሰን ይቻላል።",
            "የማሳወቂያዎች ቆይታ በነባሪነት ወደ ፬ ሰዓታት እንዲራዘም ተደርጓል።",
            "ጸጥታ የሚጠበቅባቸው ሰዓታት ካርድ ከሌሎች ማስታወሻዎች ጋር ወጥ ሆኖ በአንድ ጊዜ መጀመሪያና መጨረሻ ሰዓትን ለመምረጥ ተስተካክሏል።",
            "የዓመታዊ ንባብ ዕቅዶች ወደ ኋላ ለቀረ አንባቢ ቀጥሎ የሚገባውን ዕለት በትክክል እንዲያመለክትና እንዲያካክስ ተስተካክሏል።",
            "በዋናው ገጽ የአበው ምክር አቀራረብ፣ በጉዞ ገጽና በውዳሴ ማርያም የመልክዕ ርዕሶች ላይ የታዩ ድግግሞሾች ተስተካክለዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.8.0",
        title = "Complete 1962 Amharic Bible, Settings UI Redesign, and Streamlined Support",
        titleAm = "የ፲፱፻፶፬ቱ የአማርኛ መጽሐፍ ቅዱስ፣ የተስተካከለ የቅንብሮች ገጽ እና አዲስ የእርዳታ ክፍል",
        changes = listOf(
            "Integrated digitized 1962 publication Bible text proofread and formatted with traditional Ge'ez chapter headings and numerals.",
            "Standalone Psalter and canonical Horologium prayer hours preserve traditional Ethiopian Orthodox LXX translation.",
            "Redesigned reminder settings with split-action cards: tap the card to change times via time picker, switch toggles independently.",
            "De-cluttered Settings with streamlined 'About Sinq' and 'Help & Feedback' support sheet.",
            "Updated reading plans (360-day, 180-day, and 150-day psalter) aligned with the digitized text.",
        ),
        changesAm = listOf(
            "በመጻሕፍት ክፍል የሚገኘው የአማርኛ መጽሐፍ ቅዱስ ከታተመው የ፲፱፻፶፬ ዓ.ም ቅጂ በዲጂታል መንገድ ተጣርቶ፣ በግእዝ ቁጥሮችና ምዕራፎች ተስተካክሎ ቀርቧል።",
            "ለብቻው ለሚነበበው መዝሙረ ዳዊትና ለሰባቱ ሰዓታት ጸሎት የቀደመው የ፹፩ዱ የኢትዮጵያ ኦርቶዶክስ ተዋሕዶ የትርጉም ቅጂ እንዲጠበቅ ተደርጓል።",
            "የማስታወሻዎች ገጽ በአዲስ የተከፈለ ካርድ (Split Card) ተሻሽሏል፤ ካርዱን በመጫን ሰዓት በቀጥታ መምረጥ፣ ማብሪያ/ማጥፊያውን በመጫን ማስታወሻዎችን ማብራትና ማጥፋት ይቻላል።",
            "የቅንብሮች የታችኛው ክፍል ከውዝግብ በጸዳ መልኩ ወደ 'ስለ ስንቅ' እና 'እርዳታና ድጋፍ' ተጠቃሏል።",
            "የመጽሐፍ ቅዱስ ንባብ ዕቅዶች (የ፫፻፷ ቀን፣ የ፩፻፹ ቀን እና የ፩፻፶ ቀን የመዝሙር ንባብ) ከአዲሱ ጽሑፍ ጋር ተጣጥመው ተዘጋጅተዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.9",
        title = "Google Play Protection Compatibility (API 24+)",
        titleAm = "የጉግል ፕሌይ ጥበቃና ዝቅተኛ የአንድሮይድ ስሪት (API 24+) ማሻሻያ",
        changes = listOf(
            "Raised minimum supported Android version to Android 7.0 Nougat (API 24) to satisfy Google Play Automatic App Protection requirements.",
        ),
        changesAm = listOf(
            "የጉግል ፕሌይ ራስ-ሰር የመተግበሪያ ጥበቃ ደንብን ለማሟላት ዝቅተኛው የአንድሮይድ ስሪት ወደ አንድሮይድ 7.0 (API 24) ከፍ እንዲል ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.8",
        title = "Liturgical Eve on Gitsawe Widget, Database Optimization, and JSON Minification",
        titleAm = "የዋዜማ ምልክት በግጻዌ ዊጅት፣ የፍለጋ ዳታቤዝ እና የፋይል ማመቅ ማሻሻያ",
        changes = listOf(
            "Gitsawe home widget now prominently displays Eve (ዋዜማ) with date and feast attribution during the liturgical evening rollover.",
            "Optimized SQLite full-text search corpus database with index defragmentation and page tuning, saving ~2 MB.",
            "Minified bundled lectionary and daily quotes JSON files, eliminating redundant whitespace overhead.",
        ),
        changesAm = listOf(
            "የዕለቱ ግጻዌ ዊጅት በምሽቱ የዋዜማ መግቢያ ወቅት የዕለቱንና የበዓሉን ዋዜማ በጉልህ እንዲያሳይ ተደርጓል።",
            "የፍለጋ ዳታቤዙን (sinq_corpus.db) ገጾች በማመቅና ክፍተቶችን በማጥበብ መጠኑ በ ~2 ሜጋባይት እንዲቀንስ ተደርጓል።",
            "የግጻዌና የአበው ምክር JSON ፋይሎች ያለ አላስፈላጊ ክፍተት እንዲታመቁ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.7",
        title = "Liturgical Purity, Live Card Sharing, Notification Retention, and Journal Integration",
        titleAm = "የሰዓታት ንባባት ሥርዓት፣ የቀጥታ የብራና ካርድ ማጋሪያ፣ የማንቂያ ሰዓት ቆይታ እና የማስታወሻ ማሻሻያ",
        changes = listOf(
            "Restored canonical prayer hours strictly to Biblical canon (Psalms and Gospel) and locked Amharic liturgical titles in English view.",
            "Added live WYSIWYG card sharing preview with Square (1:1) and Story (9:16) aspect ratios, centered layouts, and authentic illuminated manuscript borders.",
            "Ensured Desert Fathers sayings reminder notifies strictly once per day at user-configured times.",
            "Added customizable notification retention timeout (30m, 1h, 2h, 4h, 6h, Never) with automatic system dismissal.",
            "Replaced reader auto-hiding timer with deliberate double-tap immersion, permanently fixing the Appearance bottom sheet dismissal.",
            "De-boxed annual devotional heatmap on the Journey page and integrated Journal into the header and feed.",
        ),
        changesAm = listOf(
            "የሰዓታት ጸሎት ንባባት ሙሉ በሙሉ በቀኖናዊው የመዝሙርና የወንጌል ሥርዓት ብቻ እንዲሆኑ ተስተካክለው በውጭ ቋንቋም የሥርዓተ ቤተ ክርስቲያን መጻሕፍት መጠሪያዎች በአማርኛ እንዲቆዩ ተደርጓል።",
            "ጥቅሶችን በብራና ካርድ ሲያጋሩ የቀጥታ ቅድመ እይታ (Square 1:1 እና Story 9:16)፣ የተስተካከለ ማዕከላዊ አቀማመጥ እና ከስሜት ገላጭ ምስል (emoji) የጸዳ ቅዱስ ውበት ተካቷል።",
            "የአበው ምክር ማንቂያ በቀን አንድ ጊዜ በተጠቃሚው በተመረጠው ሰዓት ብቻ እንዲደርስ ተስተካክሏል።",
            "የማንቂያ መልእክቶች ከስክሪን ላይ በራሳቸው የሚጠፉበትን የጊዜ ገደብ (30ደ፣ 1ሰ፣ 2ሰ፣ 4ሰ፣ 6ሰ፣ አይጥፋ) በምርጫ ማዘጋጀት ተችሏል።",
            "የንባብ ገጾች በድንገት እንዳይደበቁና ቅንብሮች እንዳይዘጉ በባለሁለት መታ (double-tap) ብቻ እንዲገለጡ ተደርጓል።",
            "የጉዞ ገጽ ዓመታዊ ካርታ ክፍት ሆኖ እንዲታይ እንዲሁም የማስታወሻው ክፍል ከላይና በመሃል ምቹ በሆነ መንገድ እንዲዋቀር ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.6",
        title = "Kenona Spiritual Rules in Journal, Desert Fathers Sayings Hub, and Devotional Heatmap Polish",
        titleAm = "የቀኖና ጸሎትና የሥርዓት ክፍል በማስታወሻ፣ የአበው ምክር ማዕከል እና የጸሎት ጉዞ ካርታ ማሻሻያ",
        changes = listOf(
            "Added dedicated ቀኖና (Kenona) section to Journal with filter chips and 6 authentic devotional presets.",
            "Created Desert Fathers Sayings Hub screen for browsing all 844 patristic sayings with search and prayer reflection.",
            "Added opt-in randomize daily quote reminder setting in Settings and Desert Fathers Hub.",
            "Polished homepage Desert Fathers row with a 1-line quote preview and direct Hub button.",
            "Renamed Prayer List to የጸሎት መዝገብ while preserving the single-column diptych layout.",
            "Restored horizontal 366-day devotional year heatmap grid and classic reader layout.",
        ),
        changesAm = listOf(
            "በማስታወሻ ውስጥ የቀኖና ጸሎትና የትሩፋት ክፍል ከ ፮ የጸሎት ምርጫዎች ጋር (ስግደት፣ ውዳሴ ማርያም፣ መጽሐፈ ሰዓታት ወዘተ) ተካቷል።",
            "ሁሉንም ፰፻፵፬ቱን የአበው ምክሮች ለማንበብ፣ ለመፈለግና ለማሰላሰል የሚያስችል ልዩ የአበው ምክር ማዕከል ተዘጋጅቷል።",
            "የየዕለቱን የአበው ምክር ማስታወሻ በዘፈቀደ የመላክ አማራጭ በቅንብሮች ውስጥ ተጨምሯል።",
            "በመነሻ ገጽ ላይ የአበው ምክር በአንድ መስመር ብቻ እንዲታይና በቀጥታ ወደ ማዕከሉ የሚያደርስ አዝራር ተዘጋጅቷል።",
            "የጸሎት ስሞች ማስታወሻ «የጸሎት መዝገብ» ተብሎ በአንድ አምድ አቀራረብ ተስተካክሏል።",
            "አግድም የሚዘረጋው የ ፫፻፷፮ቱ ቀናት የጸሎት ጉዞ ሰንጠረዥና የቀደመው የንባብ ገጽ ገጽታ ተመልሷል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.5",
        title = "Major Architectural, Accessibility, Liturgical & Devotional System Upgrade",
        titleAm = "ዋነኛ የመተግበሪያው መዋቅር፣ የተደራሽነት፣ የሥርዓተ ቤተ ክርስቲያንና የጸሎት ሕይወት ማሻሻያ",
        changes = listOf(
            "Enhanced homophone-folding search engine with exact-orthography match priority ranking and Ge'ez numeral conversions.",
            "Accessible week-by-week List View alternative to the 53x7 year heatmap, designed for TalkBack screen readers.",
            "Full-screen typography option to follow system font scale for readers needing larger accessibility type.",
            "Unified Backup Envelope (Schema v4) with SHA-256 integrity checksum, atomic Merge/Replace restore, and air-gapped confession privacy.",
            "Vigil Black OLED theme with full WCAG 2.1 AA/AAA contrast conformance across all themes.",
            "Authentic Manuscript Card generator for sharing scripture and liturgical prayers on illuminated vellum.",
            "Adaptive tablet layouts with navigation rail and two-pane parallel Scripture reading on wide screens.",
            "Paged leaf reader mode with 20% edge taps, chrome toggle, and verse-anchored position memory across font resizing.",
        ),
        changesAm = listOf(
            "የተሻሻለ የሆሄያት ማመሳሰያ ፍለጋ ትክክለኛውን የፊደል አጻጻፍ ቅድሚያ በመስጠትና የግእዝ ቁጥሮችን በመደገፍ ተዘጋጅቷል።",
            "ለዓይነ ሥውራን (TalkBack) ምቹ የሆነ የሳምንት በሳምንት የጸሎት ጉዞ ዝርዝር እይታ በቅንብሮች ውስጥ ተካቷል።",
            "የስልኩን የፊደል መጠን (System font scale) በቀጥታ መከተል የሚያስችል አዲስ ምርጫ ተጨምሯል።",
            "አስተማማኝ የውሂብ ማስቀመጫ (v4 Backup) ከክለሳ ቁጥጥር (SHA-256)፣ ከደህንነት ቅጂዎችና ከንስሐ ማስታወሻ ጥበቃ ጋር ተዘጋጅቷል።",
            "ለዓይን እረፍት የሚሰጥ ጥቁር ገጽታ (Vigil Black OLED) እና ከፍተኛ የንባብ ንፅፅር (WCAG AAA) ተሟልቷል።",
            "የቅዱሳት መጻሕፍትና የጸሎት ጥቅሶችን በብራና መልክ ለማጋራት የሚያስችል ልዩ የካርድ ማመንጫ ተካቷል።",
            "ለታብሌትና ለሰፊ ስክሪኖች የሚመች የጎን ማውጫ እና ባለ ሁለት ገጽ ትይዩ የንባብ እይታ ተዘጋጅቷል።",
            "ገጽ በገጽ የማንበቢያ ሁነታ ከዳርቻ ንክኪዎችና የፊደል መጠን ሲቀየር ካለበት ጥቅስ ሳይጠፋ የመቆየት ችሎታ ጋር ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.7.0",
        title = "Tri-mode language configuration, horizontal prayer scroll with shadow affordances, floating journal button, and comprehensive Amharic orthographic review",
        titleAm = "ባለ ሦስት ደረጃ የቋንቋ ምርጫ፣ ተንሸራታች የሰዓታት ጸሎት ሰሌዳ፣ ተንሳፋፊ የማስታወሻ አዝራርና የተሟላ የአማርኛ ፊደላት ማስተካከያ",
        changes = listOf(
            "Added explicit tri-mode language selection: Bilingual (Amharic + English), Strict English, and Strict Amharic across all screens.",
            "Transformed Journey canonical hours list into a smooth horizontal scroll row with dynamic edge shadow gradients, chevrons, and tactile card elevation.",
            "Introduced a persistent Floating Action Button (FAB) for the spiritual journal, accessible at all scroll positions on the Journey screen.",
            "Enhanced manuscript heatmap density by streamlining percentage and fast metrics, moving the calendar view higher up the screen.",
            "Conducted a comprehensive Amharic orthographic and liturgical review, correcting classical spellings and standardizing Ge'ez numerals in liturgical quotas.",
        ),
        changesAm = listOf(
            "ሦስት የቋንቋ አማራጮች ተካተዋል፡ አማርኛና እንግሊዝኛ በአንድነት፣ እንግሊዝኛ ብቻ፣ እና አማርኛ ብቻ።",
            "በጉዞ ገጽ ላይ የሰዓታት ጸሎት ዝርዝር ወደ አግድም ተንሸራታች ተቀይሮ የጥላና የመሸጋገሪያ ምልክቶች ተጨምረውለታል።",
            "በጉዞ ገጽ ላይ በማንኛውም ቦታ በቀላሉ ማስታወሻ ለመጻፍ የሚያስችል ተንሳፋፊ አዝራር (FAB) ተዘጋጅቷል።",
            "የዓመቱን የጸሎት ሰሌዳ ይበልጥ ጎልቶ እንዲታይ ለማድረግ አላስፈላጊ መረጃዎች ተነስተው ሰሌዳው ወደ ላይ ከፍ እንዲል ተደርጓል።",
            "በመላው መተግበሪያ ላይ ትክክለኛ የሥርዓተ ቤተ ክርስቲያን ቃላትና የፊደላት አጻጻፍ ተስተካክለው በግእዝ ቍጥሮች ተደራጅተዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.6.0",
        title = "Unified manuscript heatmap plate, zero-gap Journey header, annual devotion progress, and liturgical micro-marks",
        titleAm = "የተዋሃደ የብራና ሰሌዳ ሙቀት-ሰንጠረዥ፣ የተስተካከለ የጉዞ ርእስ፣ ዓመታዊ የጸሎት እድገትና የበዓላት ምልክቶች",
        changes = listOf(
            "Eliminated dead space in the Journey screen heatmap header by unifying the year switcher, date picker, and devotion count directly into the manuscript plate.",
            "Added an annual devotion progress bar measuring completed prayer days against total eligible calendar days.",
            "Enriched heatmap cells with sacred illumination micro-crosses (✦) for full prayer days (level 3+), today's radiant gold beacon ring, and subtle month boundary separators.",
            "Expanded compact Home heatmap to 12 weeks with today beacon rings and holy day devotion indicators.",
        ),
        changesAm = listOf(
            "በጉዞ ገጽ ላይ የነበረው ክፍተት ተወግዶ የዓመተ ምሕረት መቀያየሪያው፣ የቀን መምረጫውና የተጸለዩ ቀናት ቍጥር በብራና ሰሌዳው አናት ላይ በአንድነት ተካተዋል።",
            "በዓመቱ ውስጥ ከተጸለዩት ቀናት አንጻር አጠቃላይ የጸሎት እድገትን የሚያሳይ የወርቅ መስመር ተካቷል።",
            "በጸሎት ሰሌዳው ላይ ሙሉ የጸሎት ቀናትን የሚያመላክቱ የመስቀል ቅርጾች (✦)፣ የዛሬ ቀን ማድመቂያና የወራት መለያ መስመሮች ተጨምረዋል።",
            "በዋናው ገጽ ላይ ያለው አጭር የጸሎት ሰሌዳ ወደ ፲፪ ሳምንታት አድጎ የዛሬና የሙሉ ጸሎት ቀናት መለያዎችን አካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.14",
        title = "Comprehensive UI, design, and accessibility polish across home hero, habit heatmaps, reading, and search",
        titleAm = "የገጾች ቅርጽ፣ የተደራሽነት እና የውበት ማሻሻያ በዋናው፣ በጉዞ፣ በንባብና በፍለጋ ገጾች ላይ",
        changes = listOf(
            "Refactored Gitsawe card on Home to an accented Sinq card, allowing the prayer Now card to reign as the singular visual hero.",
            "Standardized horizontal page margins across settings and customization screens to the canonical Spacing.screen (24dp) design token.",
            "Added rich TalkBack accessibility descriptions to both compact and year heatmaps, and enlarged inspection chevrons to 44dp.",
            "Replaced secular icons on Wudase Maryam and LXX Psalter with authentic liturgical Church and codex emblems.",
            "Guarded center dots in the compact heatmap to eliminate visual moiré while keeping the full-year view compact.",
            "Eliminated search result loading flicker during debounce typing, merged TalkBack announcements for Ge'ez numeral gutters, and scaled reading divider air dynamically.",
        ),
        changesAm = listOf(
            "በዋናው ገጽ ላይ የግጻዌ ካርድ ቅርጽ ተስተካክሎ የሰዓታት ካርዱ ዋነኛ ትኩረት እንዲሆን ተደርጓል።",
            "በሁሉም የማስተካከያ ገጾች ላይ የጎን ክፍተቶች በወጥ መልክ ወደ ፳፬ ዲፒ (Spacing.screen) ተስተካክለዋል።",
            "ለአይን ስውራን ተጠቃሚዎች (TalkBack) በጸሎት ሰሌዳው ላይ የተሟላ የዕለታትና የጾም መረጃ ተካቷል፤ የቀናት መቀያየሪያ ቀስቶችም ለመንካት አመቺ ሆነዋል።",
            "በውዳሴ ማርያምና በመዝሙረ ዳዊት ላይ የነበሩ ምልክቶች በቤተክርስቲያንና በመጽሐፍ ቅዱስ ሥርዓት ምልክቶች ተተክተዋል።",
            "በታመቀው የዓመት የጸሎት ሰሌዳ ላይ የነጥቦች መደራረብ ተስተካክሎ ይበልጥ ጥርት ብሎ እንዲታይ ተደርጓል።",
            "በፍለጋ ገጽ ላይ በሚተየብበት ወቅት የውጤቶች መጥፋት ተስተካክሏል፤ የንባብ ገጽ መስመር ክፍተቶችም በትልልቅ ፊደላት ላይ እንዲመጣጠኑ ተደርገዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.13",
        title = "Compact Journey page prayer strips and habit rows, button-like Today manage control, and animated dawn horizon logo on Memento Mori",
        titleAm = "የታመቀ የጉዞ ገጽ የሰዓታትና የሥርዓታት ረድፎች፣ ጎልቶ የሚታይ የማስተካከያ አዝራር፣ እና በሞትን አስብ ገጽ ላይ የተካተተ የንጋት አርማና መስቀል",
        changes = listOf(
            "Compacted prayer hour strips to a sleek 34dp height with tight vertical padding to reduce screen gaps.",
            "Compacted habit rows to 36dp height with crisp 16dp status rings and tighter text margins.",
            "Transformed the Today section 'Manage' text into a noticeable, subtle button pill with liturgical gold accent and bold typography.",
            "Enhanced the Memento Mori opening breath with the animated dawn horizon line, rising sun dome, central cross, and 6 unfurling sun rays matching the Sinq emblem.",
        ),
        changesAm = listOf(
            "በጉዞ ገጽ ላይ የሰዓታት ጸሎት ረድፎች ቁመት ወደ ፴፬ ዲፒ በመቀነስ አላስፈላጊ ክፍተቶች ታምቀዋል።",
            "የዕለታዊ ሥርዓታት ረድፎች ቁመት ወደ ፴፮ ዲፒ እና ክብ መመልከቻው ወደ ፲፮ ዲፒ በመቀነስ ይበልጥ የታመቀ ሆኗል።",
            "በዛሬው ክፍል ስር የሚገኘው 'ማስተካከያ' ጎልቶ በሚታይና በሚያምር የወርቅ ቃና ባለው የአዝራር ቅርጽ ተሻሽሏል።",
            "የመክፈቻው 'ሞትን አስብ' ገጽ በስንቅ የንጋት አድማስ መስመር፣ የፀሐይ መውጣት፣ የመስቀል ከፍታ እና የጨረሮች እንቅስቃሴ በሚያምር አኒሜሽን ተውቧል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.12",
        title = "Ethiopian Beeswax candle in gentle stillness, Sacred Manuscript Folio heatmap plate with fasting dot and perforations, and compact interactive day inspection",
        titleAm = "የኢትዮጵያ ንብ ሰም ጧፍ በእርጋታ፣ የብራና ሰሌዳ የጸሎት ግጻዌ ከጾም ነጥብና ከተበሳሱ ጠርዞች ጋር፣ እና የተሟላ የዕለታት መረጃ",
        changes = listOf(
            "Reimagined the daily prayer candle with Ethiopian church beeswax (ቱዋፍ) organic depth, crater pool, glowing ember tip, and gentle stillness harmonic sway and convection breathing.",
            "Enclosed Home and Journey prayer heatmaps in a traditional Ethiopian manuscript folio (የብራና ሰሌዳ) with gold fillet framing, corner rosettes (፨), center sacred dot (●), and perforated/dashed fasting edges.",
            "Selecting any day on the Journey year heatmap immediately opens the day inspection card showing canonical hours prayed, habits completed, active fasts, and written reflections with day navigation chevrons.",
            "Streamlined Journey heatmap footprint to a compact 11dp cell pitch, lowering grid height by ~40% and surfacing 5–6 months on screen simultaneously.",
        ),
        changesAm = listOf(
            "የዕለቱ የጸሎት ጧፍ በኢትዮጵያ ቤተ ክርስቲያን የንብ ሰም (ቱዋፍ) ቅርጽ፣ የሰም ኩሬ፣ የሚበራ የፈትል ፍም እና በእርጋታ በሚወዛወዝ ህያው ነበልባል ተሻሽሏል።",
            "የመነሻ እና የጉዞ የጸሎት ግጻዌ በባህላዊ የብራና ሰሌዳ ክፈፍ፣ የማዕዘን ፨ ምልክቶች፣ የጾም ነጥብ (●) እና የተበሳሱ ጠርዞች ተውቧል።",
            "በዓመቱ ግጻዌ ላይ ማንኛውንም ቀን በመጫን የተጸለዩትን የሰዓታት ጸሎታት፣ የተፈጸሙ መንፈሳዊ ልምዶችን፣ የጾም ስሞችን እና የማስታወሻ ጽሑፎችን በቀጥታ መመልከት ይቻላል።",
            "የጉዞ ግጻዌ ቁመቱ በ፵% በመቀነሱ ፭ እስከ ፮ ወራትን በአንድ ጊዜ በስክሪኑ ላይ ያለ መጣበብ በግልጽ ለማየት ያስችላል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.11",
        title = "Synaxarium Arke correction, Wudase Amlak prayer book, and English NKJV Bible integration",
        titleAm = "የስንክሳር አርኬ እርማት፣ የውዳሴ አምላክ የጸሎት መጽሐፍ እና የእንግሊዝኛ መጽሐፍ ቅዱስ (NKJV) ማካተት",
        changes = listOf(
            "Audited, verified, and corrected all 1,017 Synaxarium Arke strophes across the entire liturgical year against authentic church manuscripts.",
            "Added the complete 8 daily prayer sections of Wudase Amlak (ውዳሴ አምላክ በአማርኛ) under the Church Books (የጸሎት መጻሕፍት) shelf.",
            "Wired English New King James Version (NKJV) Bible translation with bilingual parallel reader toggles, verse selection, and global search.",
            "Added a What's New update dialog highlighting major liturgical content additions upon version update.",
        ),
        changesAm = listOf(
            "በዓመቱ ሙሉ የሚገኙት ፩ሺህ፲፯ቱ የስንክሳር አርኬዎች ከትክክለኛ የቤተ ክርስቲያን የብራና ቅጂዎች ጋር ተገናዝበው ሙሉ በሙሉ ተስተካክለዋል።",
            "ከዘወትር እስከ እሑድ ያሉትን ፰ቱን የውዳሴ አምላክ የጸሎት ክፍሎች በቤተ ክርስቲያን መጻሕፍት (የጸሎት መጻሕፍት) ስር ተካተዋል።",
            "የእንግሊዝኛ መጽሐፍ ቅዱስ (NKJV) ተካቷል፤ በአማርኛና በእንግሊዝኛ ጎን ለጎን ለማንበብና ለማነጻጸር ያስችላል።",
            "በአዳዲስ እትሞች የተካተቱ ዋና ዋና መንፈሳዊ ይዘቶችን የሚያሳይ 'ምን አዲስ ነገር አለ' ማሳወቂያ ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.10",
        title = "Future date checklist reminders, Scripture Psalms reader with highlights, and web guide styling",
        titleAm = "የወደፊት ቀናት የማረጋገጫ ማስታወሻዎች፣ የመዝሙረ ዳዊት ቅዱሳት መጻሕፍት ንባብ ከቀለም ምልክት ጋር፣ እና የድረ-ገጽ መመሪያ",
        changes = listOf(
            "Restricted future-date journal entries to checklists with liturgical guidance banner, preserving reflections for the present day while supporting advance task planning.",
            "Tapping checklist reminder notifications now deep-links directly to the target entry and date in the Journal.",
            "Accessing Psalms from Books & Scripture now opens the Scripture Reader with verse selection, 4-color highlights, bookmarks, notes, and copying, while devotional prayer retains the classic Psalter.",
            "Polished the web liturgical manual and user guide with responsive sidebar, real-time search, and bilingual navigation.",
        ),
        changesAm = listOf(
            "የወደፊት ቀናት ማስታወሻዎች ለማረጋገጫ ዝርዝር (Checklist) ብቻ ክፍት ሆነው ተገቢውን መንፈሳዊ መመሪያ እንዲያሳዩ ተደርጓል።",
            "የማረጋገጫ ዝርዝር ማስታወሻ ሲደርስ ማሳወቂያውን በመጫን በቀጥታ ወደ ተዘጋጀለት ቀን እና ማስታወሻ ገጽ ይገባል።",
            "በመጻሕፍት ክፍል የሚገኘው መዝሙረ ዳዊት ልክ እንደ ሌሎች የቅዱሳት መጻሕፍት ክፍሎች በቁጥር መምረጥ፣ በ፬ ቀለማት ማድመቅ፣ ማስታወሻ መያዝ እና መቅዳት እንዲያስችል ተደርጓል።",
            "የድረ-ገጽ የተጠቃሚ መመሪያው የጎን ማውጫ፣ የቀጥታ ፍለጋ እና የሁለቱም ቋንቋዎች ድጋፍ ተሟልቶለታል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.9",
        title = "Home Psalter button polish, Wudase Maryam stability, and web manual redesign",
        titleAm = "የመነሻ ገጽ መዝሙረ ዳዊት አዝራር ማስተካከያ፣ የውዳሴ ማርያም ጥንካሬ እና የተሟላ የድረ-ገጽ መመሪያ",
        changes = listOf(
            "Polished Home screen Psalter button label to always display 'መዝሙረ ዳዊት' alongside the daily psalm range caption.",
            "Hardened Wudase Maryam screen against page index boundary errors and ensured reliable initial section navigation from Home.",
            "Completely redesigned and styled the web User Guide & Liturgical Manual (guide.html) with a responsive 2-column layout, sticky sidebar, real-time search, bilingual toggle, and unified site navigation.",
        ),
        changesAm = listOf(
            "በመነሻ ገጽ ላይ የሚገኘው የመዝሙረ ዳዊት አዝራር ስም በትክክል 'መዝሙረ ዳዊት' እና የዕለቱን ምዕራፍ እንዲያሳይ ተስተካክሏል።",
            "የውዳሴ ማርያም ገጽ ከመነሻ ገጽ ሲከፈት ሊያጋጥም የሚችለው መቋረጥ ተፈትቶ አስተማማኝ እንዲሆን ተደርጓል።",
            "የድረ-ገጽ የተጠቃሚ መመሪያው (guide.html) በሁለት ዓምድ የተደራጀ ዘመናዊ ቅርጽ፣ የቀጥታ ፍለጋ፣ የቋንቋ መቀየሪያና የድረ-ገጽ ማውጫ እንዲኖረው ተደርጎ በድጋሚ ተሰናድቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.8",
        title = "Light mode default, Library codex structure, Church books typography polish, and Journal refinement",
        titleAm = "የብርሃናማ ገጽታ ቅድመ-ምርጫ፣ የቤተ መጻሕፍት ቀኖናዊ አደረጃጀት፣ የመጻሕፍት ፊደላት ማስተካከያ እና የማስታወሻ ማሻሻያ",
        changes = listOf(
            "Configured light mode (Sacred Ivory / Parchment) as the app-wide initial default theme on first launch.",
            "Reverted Library screen to its clean canonical single ቅዱሳት መጻሕፍት entry pointing to the full 81-book canonical structure.",
            "Standardized typography across Church book shelves (ShelfRow and BookRow) to clean titleMedium, eliminating bold reading fonts on buttons.",
            "Removed daily feast names from Journal entry cards and headers to keep prayer reflections clean and focused.",
            "Synchronized liturgical user manual (guide.html) with website navigation and site generator.",
        ),
        changesAm = listOf(
            "መተግበሪያው ለመጀመሪያ ጊዜ ሲከፈት በነባሪነት የብርሃናማ (Sacred Ivory) ገጽታ እንዲጠቀም ተደርጓል።",
            "የቤተ መጻሕፍት ገጽ ወደ ነጠላ 'ቅዱሳት መጻሕፍት' መግቢያ ተመልሶ የ፹፩ዱን መጻሕፍት ሙሉ ቀኖና እንዲያሳይ ተደርጓል።",
            "በሌሎች መጻሕፍት መደርደሪያ ላይ የነበሩት ደማቅ የብራና ፊደላት ተስተካክለው ከመተግበሪያው መደበኛ ፊደላት ጋር እንዲጣጣሙ ተደርጓል።",
            "በማስታወሻ ገጽ ላይ የዕለቱን በዓል ስም የማሳየቱ አሠራር ተወግዷል።",
            "የድረ-ገጽ አጠቃቀም መመሪያው (guide.html) ከድረ-ገጹ ማውጫና አገናኞች ጋር ሙሉ በሙሉ ተገናኝቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.7",
        title = "Interactive heatmap day inspection card, direct Horologium reader jump, and habit management",
        titleAm = "የዓመቱ የጉዞ ካርታ ዝርዝር መመልከቻ፣ የቀጥታ የሰዓታት ጸሎት ንባብ እና የልማዶች አስተዳደር ማሻሻያ",
        changes = listOf(
            "Added an interactive Day Inspection Card below the year heatmap showing canonical hours, kept habits, active fasts, and a button to view that day's journal entry.",
            "Long-pressing an hour strip chip or tapping a chip in the day inspector opens the Horologium reader directly to that hour's prayers.",
            "Added a discreet አስተካክል (Manage) text button in the Habits section header for quick access to habit configuration.",
            "Added habit cadence guidance advising daily disciplines for habits and Journal checklists for periodic tasks, with optional checklist reminders.",
        ),
        changesAm = listOf(
            "በዓመቱ የጉዞ ካርታ ላይ የተመረጠውን ዕለት የተከናወኑ የሰዓታት ጸሎታት፣ ልማዶች፣ አጽዋማት እና የተጻፈ ማስታወሻ በቀጥታ የሚያሳይ ዝርዝር ካርድ ተዘጋጅቷል።",
            "የሰዓታት መምረጫውን ረዘም ላለ ጊዜ በመጫን ወይም በዝርዝር ካርዱ ላይ ያለውን ሰዓት በመንካት በቀጥታ ወደ ሰዓቱ ጸሎት ንባብ መግባት ይቻላል።",
            "በልማዶች ርዕስ ስር ልማዶችን በቀጥታ ለማስተካከል የሚያስችል 'አስተካክል' የሚል አዝራር ተጨምሯል።",
            "ልማዶች የዕለት ተዕለት እንዲሆኑና አልፎ አልፎ ለሚከናወኑ በማስታወሻ ዝርዝር እንዲጠቀሙ የሚጠቁም መመሪያ እና የማስታወሻ ማሳሰቢያ ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.6",
        title = "Unified home hairline dividers, HeroCard feedback in settings, and horizontal journal day strip",
        titleAm = "የተጣጣመ የመነሻ ገጽ መስመሮች፣ የተሻሻለ የአስተያየት መስጫ ገጽ እና የማስታወሻ ዕለታት አግድም ዝውውር",
        changes = listOf(
            "Replaced the 30-day square grid on the Journal screen with an interactive, horizontally scrollable day strip with weekday labels and Ge'ez numerals.",
            "Merged the Today journey row and Desert Father saying on the Home dashboard into a single hairline block sharing a middle divider line.",
            "Adopted the canonical Gitsawe HeroCard design for the Settings feedback card with liturgical contrast across light and dark themes.",
            "Closed accessibility and touch target gaps across Manage Hours, Marks, Penance, Search, About, and Special Habits.",
        ),
        changesAm = listOf(
            "በማስታወሻ ገጽ ላይ የወሩን ዕለታት ወደ ጎን በማሸብለል በቀላሉ ለመመልከትና ወደ ተጻፈበት ማስታወሻ በቀጥታ ለመሄድ የሚያስችል አግድም ዝውውር ተዘጋጅቷል።",
            "የመነሻ ገጽ ላይ 'ዛሬ' እና 'የአበው ምክር' የተባሉት ክፍሎች መስመሮቻቸው ተዋህደው በአንድ ማዕከላዊ መስመር እንዲለያዩ ተደርጓል።",
            "በቅንብሮች ውስጥ የሚገኘው የአስተያየት መስጫ ገጽ በመነሻ ገጽ በሚገኘው የግብጸዋ ካርድ ዲዛይን መሰረት ተስተካክሏል።",
            "የሰዓታት አስተዳደር፣ ምልክቶች፣ የንስሐ እና የፍለጋ ገጾች የንክኪ እና የአጠቃቀም ምቾታቸው ተሻሽሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.5",
        title = "Settings feedback card, horizontal journal day strip, and clock picker alignment",
        titleAm = "ጎልቶ የወጣ የአስተያየት መስጫ ገጽ፣ የማስታወሻ ዕለታት አግድም ዝውውር እና የሰዓት መምረጫ ማስተካከያ",
        changes = listOf(
            "Replaced nested settings row with a bold, dedicated liturgical feedback card with direct action button.",
            "Replaced the 30-day square grid on the Journal screen with an interactive, horizontally scrollable day strip with weekday labels and Ge'ez numerals.",
            "Made Ethiopian year heatmap cells directly clickable and added a calendar picker button.",
            "Fixed clock time picker alignment and edge-clipping across all reminder and alarm dialogs.",
        ),
        changesAm = listOf(
            "በቅንብሮች ውስጥ አስተያየት በቀላሉ ለመስጠት የሚያስችል ልዩ፣ ውብና ጎልቶ የሚታይ የወርቅና አረንጓዴ ቀለም መድረክ ተዘጋጅቷል።",
            "በማስታወሻ ገጽ ላይ የወሩን ዕለታት ወደ ጎን በማሸብለል በቀላሉ ለመመልከትና ወደ ተጻፈበት ማስታወሻ በቀጥታ ለመሄድ የሚያስችል አግድም ዝውውር ተዘጋጅቷል።",
            "የዓመቱን የጸሎት ሁኔታ የሚያሳየው ሠንጠረዥ እያንዳንዱ ዕለት ሲነካ እንዲመረጥ ተደርጎ የቀን መቁጠሪያ አዶ ተካቷል።",
            "የማንቂያና የጸሎት ማሳሰቢያ ሰዓት መምረጫው ጠርዝ ሳይቆረጥና ሳይዛነፍ በትክክል እንዲታይ ተስተካክሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.4",
        title = "Distraction-free prayer mode, universal reading progress bars, and Mahlet screen redesign",
        titleAm = "ያለ ትኩረት የሚከፋፍል የጸሎት ሁነታ፣ የንባብ ሂደት ማሳያ እና የማኅሌት ገጽ ማሻሻያ",
        changes = listOf(
            "Integrated system bar immersion and soft auto-hide of controls after 3s of stillness or on scroll for Hourly Prayers, Daily Psalms, and Wudase Maryam.",
            "Added subtle 2dp golden reading progress bars across all scripture and devotional reading screens.",
            "Redesigned Mahlet index with header action search, Ethiopian month pills with Ge'ez count badges, and 48dp liturgical service buttons.",
        ),
        changesAm = listOf(
            "ለሰዓታት ጸሎት፣ ለዕለቱ ዳዊት እና ለውዳሴ ማርያም ትኩረትን የሚሰርቁ የስልክ ምልክቶችን (ሰዓት፣ ባትሪ፣ መልዕክቶች) የሚሰውር ሙሉ የጸሎት ሁነታ ተዘጋጅቷል።",
            "በሁሉም የንባብ ክፍሎች (መዝሙረ ዳዊት፣ ስንክሳር፣ መጽሐፍ ቅዱስ፣ ውዳሴ ማርያም፣ መጻሕፍት፣ ግጻዌ) የንባብ ሂደትን የሚያሳይ ረቂቅ ወርቃማ መስመር ተካቷል።",
            "የሥርዓተ ማኅሌት ማውጫ የፍለጋ አዶ በራስጌው ላይ በማድረግ፣ የኢትዮጵያ ወራትን በግዕዝ ቁጥር ባጅ በማስጌጥ እና ለዋዜማና ማኅሌት ምቹ ቁልፎችን በማዘጋጀት ተሻሽሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.3",
        title = "Settings hub reorganization, daily quote bookmarks, and UI card refinements",
        titleAm = "የቅንብሮች አደረጃጀት፣ የአበው ምክር ዕልባቶች እና የተሻሻሉ የመረጃ ካርዶች",
        changes = listOf(
            "Reorganized settings into 4 dedicated category hubs (Preferences, Notifications, Records, Appearance) with live status summaries.",
            "Enclosed records and copy format rows into styled SinqCard containers with semantic leading icons.",
            "Added bookmarking for Desert Fathers daily quotes with direct bookmark navigation and journaling.",
            "Added source attribution citing catenabible.com in the daily quotes sheet and share text.",
        ),
        changesAm = listOf(
            "ቅንብሮች በ4 ዋና ዋና ክፍሎች (ምርጫዎች፣ ማሳሰቢያዎች፣ መዝገብ፣ ገጽታ) ከነቀጥታ ሁኔታ መግለጫቸው ተደራጅተዋል።",
            "የመዝገብና የቅዳ ቅንብሮች ረድፎች በመለያ አዶዎችና በካርድ ቅርጽ ውብ ሆነው ተዘጋጅተዋል።",
            "ለዕለታዊ የአበው ምክር የዕልባት ድጋፍ እና በቀጥታ ወደ ማስታወሻ የመጻፍ ዕድል ተጨምሯል።",
            "ለአበው ምክር የድረ-ገጽ ምንጭ (catenabible.com) በመተግበሪያውና በማጋሪያ ጽሑፍ ላይ ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.2",
        title = "Compact keyguard widget support for lockscreen customization",
        titleAm = "ለስልክ መቆለፊያ ገጽ የሚስማማ የታመቀ የአበው ምክር መተግበሪያ (Widget)",
        changes = listOf(
            "Configured 2×1 compact cell dimensions and reduced minimum widget height for Samsung One UI and Android keyguard lockscreen editors.",
        ),
        changesAm = listOf(
            "የአበው ምክር መተግበሪያ (Widget) በሳምሰንግ እና በሌሎች ስልኮች የመቆለፊያ ገጽ ላይ በሚገባ እንዲቀመጥ የመጠኑ ልኬት ተስተካክሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.1",
        title = "Guaranteed lockscreen quote notifications and streamlined home layout",
        titleAm = "አስተማማኝ የመቆለፊያ ገጽ የአበው ምክር እና የቀለለ የመነሻ ገጽ ገጽታ",
        changes = listOf(
            "Configured guaranteed lockscreen visibility for daily quote notifications across all Android devices.",
            "Enabled daily quote lockscreen notification by default and automated startup sync.",
            "Removed annual reading plan box from home screen to restore spacious liturgical proportions to Now and Gitsawe cards.",
        ),
        changesAm = listOf(
            "የአበው ምክር ማሳወቂያ በሁሉም የአንድሮይድ ስልኮች መቆለፊያ ገጽ ላይ ያለምንም እንቅፋት እንዲታይ ተደርጓል።",
            "የአበው ምክር የመቆለፊያ ገጽ ማሳወቂያ በነባሪነት የበራ እንዲሆንና አፑ ሲከፈት ወዲያው እንዲዘጋጅ ተደርጓል።",
            "የዓመታዊ ንባብ ሳጥን ከመነሻ ገጽ እንዲነሳ ተደርጎ ለሰዓታትና ለግጻዌ ካርዶች ሰፊና ምቹ ቦታ ተሰጥቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.5.0",
        title = "Desert Fathers Daily Quotes, Lockscreen widgets, and privacy-first notifications",
        titleAm = "የአበው ምክር ዕለታዊ ቃል፣ የመቆለፊያ ገጽ መተግበሪያ (Widget) እና አስተማማኝ ማሳወቂያዎች",
        changes = listOf(
            "Added 844 Desert Fathers sayings (Apophthegmata Patrum) with continuous multi-year rotation.",
            "Introduced home and lockscreen widget for daily patristic contemplation.",
            "Configured lockscreen visibility policy: Daily Quote and Gitsawe visible; alarms and habits kept private.",
            "Added hairline quote row on Home screen opening a rich contemplation sheet with sharing and journaling.",
            "Customizable daily quote notification schedule and toggle in Settings.",
            "Refined reading plan overview with visual section badges and bookmark indicators.",
        ),
        changesAm = listOf(
            "፰፻፵፬ የአበው ምክሮች (ዜና አበው) በዓመታት ዑደት እንዳይደጋገሙ ተደርገው ተካተዋል።",
            "በመነሻ እና በመቆለፊያ ገጽ ላይ የሚቀመጥ ዕለታዊ የአበው ምክር መተግበሪያ (Widget) ተዘጋጅቷል።",
            "የመቆለፊያ ገጽ ማሳወቂያዎች ደህንነት ተስተካክሏል፦ የአበው ምክር እና ግጻዌ ብቻ በመቆለፊያ ገጽ ይታያሉ።",
            "በዋናው ገጽ ላይ የአበው ምክር ስስ መስመር ተካቷል፤ ሲነካም ቃሉን፣ ማጋሪያ እና የማስታወሻ መጻፊያ ያቀርባል።",
            "በቅንብሮች ውስጥ የአበው ምክር ማሳወቂያ ሰዓት እና ማብሪያ/ማጥፊያ ተካቷል።",
            "የንባብ ገጽ ዝርዝር በምዕራፍ መለያዎችና በዕልባት ምልክቶች ይበልጥ ተሻሽሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.4.2",
        title = "Sinksar punctuation preference, clean prayer list division, and text corrections",
        titleAm = "የስንክሳር ሥርዓተ ነጥብ ምርጫ፣ የቀለለ የጸሎት ዝርዝር እና የጽሑፍ ማስተካከያ",
        changes = listOf(
            "Added Sinksar word-spacing colon (፡) toggle in Settings under Reading & Appearance.",
            "Replaced Living and Departed headers in Prayer List with a clean dividing line.",
            "Corrected commemoration alignment for Meskerem 21 in Sinksar.",
        ),
        changesAm = listOf(
            "በቅንብሮች ውስጥ የስንክሳር ሁለት ነጥብ (፡) ማብሪያና ማጥፊያ ተካቷል።",
            "በጸሎት ዝርዝር ውስጥ የነበሩትን አርዕስቶች በማስቀረት በስሱ መስመር ተከፍለዋል።",
            "የመስከረም ፳፩ የስንክሳር ምንባብ ማስተካከያ ተደርጓል።",
        ),
    ),
    ReleaseNote(
        version = "1.4.1",
        title = "Streamlined settings hierarchy and home screen alert choice",
        titleAm = "የቅንብሮች አደረጃጀት ማሻሻያ እና በዋናው ገጽ ላይ የቀረበ የማንቂያ ምርጫ",
        changes = listOf(
            "Unified Settings into Appearance & Reading, Prayer & Reminders, and Data & About.",
            "Inlined font picker dialog, text size stepper, and prayer level selector.",
            "Surfaced 3-option alert style (Alarm, Vibrate, Notification) on Home and in Settings.",
        ),
        changesAm = listOf(
            "ቅንብሮች በ3 ግልጽ ክፍሎች (ንባብ፣ ጸሎትና ማስታወሻ፣ መረጃ) ተደራጅተዋል።",
            "የፊደል መምረጫ፣ የፊደል መጠን ማስተካከያ እና የሰዓታት መጠን በቀጥታ በቅንብሮች ገጽ ተካተዋል።",
            "የ3 አማራጮች የማንቂያ ምርጫ (ደወል፣ ንዝረት፣ ማሳወቂያ) በዋናው ገጽና በቅንብሮች ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.4.0",
        title = "Punctuation preservation, top bar language selector, and reminder setup",
        titleAm = "የሥርዓተ ነጥብ ጥበቃ፣ የቋንቋ መምረጫ ወደላይ ማዛወር እና የማስታወሻ ማስተካከያ",
        changes = listOf(
            "Preserved traditional Ethiopic punctuation and wordspaces across Sinksar and Melkea hymns.",
            "Relocated Amharic and Ge'ez language toggles to the top app bar.",
            "Streamlined onboarding into a single overview and profile setup page.",
            "Added reminder verification sheet and 3-choice alert styling (Ringing, Vibrate, Notification).",
        ),
        changesAm = listOf(
            "በስንክሳርና በመልክአ መልክዕ ጽሑፎች ላይ የነበሩ የኢትዮጵያ ሥርዓተ ነጥቦችና ቃላት መለያዎች ተጠብቀዋል።",
            "የአማርኛና የግዕዝ ቋንቋ መቀየሪያዎች ወደ ላይኛው አርዕስት አሞሌ ተዛውረዋል።",
            "የመጀመሪያ ገጽ ቅንብር ወደ አንድ ቀላል ገጽ ተጠቃሏል።",
            "የማስታወሻ ፈቃዶች ማረጋገጫ እና የ3 አማራጮች የማንቂያ ምርጫ ተካቷል።",
        ),
    ),
    ReleaseNote(
        version = "1.3.2",
        title = "Reader stepper refactoring and interactive modifier trimming",
        titleAm = "የንባብ ገጽ መቆጣጠሪያ ማስተካከል እና የአላስፈላጊ ማሻሻያዎች ቅነሳ",
        changes = listOf(
            "Inlined prayer hour stepper directly into reader, simplifying component hierarchy.",
            "Trimmed redundant sizing modifiers across buttons and language toggles.",
        ),
        changesAm = listOf(
            "የሰዓታት ንባብ መቆጣጠሪያው በቀጥታ በዋናው ገጽ እንዲካተት ተደርጓል።",
            "በአዝራሮችና በቋንቋ መቀየሪያዎች ላይ የነበሩ ድጋሚ ማስተካከያዎች ተወግደዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.3.1",
        title = "UI/UX accessibility and standardized button design system",
        titleAm = "የተደራሽነት ማሻሻያ እና የተቀናጀ የአዝራሮች ስርዓት",
        changes = listOf(
            "Standardized button design system (SinqPrimaryButton, SinqOutlinedButton, SinqDestructiveButton, SinqStepperButton).",
            "Enforced 48dp minimum interactive touch targets across toggles and steppers.",
            "Elevated primary actions in forms and confirmation dialogs with semantic error styling for deletions.",
            "Replaced raw text glyphs with accessible vector Material icons.",
        ),
        changesAm = listOf(
            "የተቀናጀ የአዝራር ንድፍ ስርዓት (ዋና፣ የተሰመረባቸው፣ የማስጠንቀቂያ እና የመቆጣጠሪያ አዝራሮች)።",
            "ለመንካት ምቹ የሆኑ የ48dp ዝቅተኛ የንክኪ ስፋት መስፈርቶች ተተግብረዋል።",
            "በመገናኛ ሳጥኖችና ቅጾች ውስጥ ዋና ዋና አዝራሮች ጎልተው እንዲታዩና ማጥፋት በቀይ ቀለም እንዲለይ ተደርጓል።",
            "የጽሑፍ ምልክቶች በይፋዊና ውብ በሆኑ የቬክተር ምስሎች (Material Icons) ተተክተዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.3.0",
        title = "Unified reader navigation and embedded Melkea hymns",
        titleAm = "የተቀናጀ የንባብ ዳሰሳ እና የመልክዕ ጸሎታት ውህደት",
        changes = listOf(
            "Unified single-line navigation bar across Wudase Maryam and Sinksar with horizontal portion track.",
            "Integrated Melkea Maryam and Melkea Yesus directly into Wudase Maryam for seamless reading.",
            "Minimalist single-button edition toggle for Amharic and Ge'ez.",
            "Preserved traditional liturgical Ge'ez punctuation and stanza numbering across Melkea hymns.",
        ),
        changesAm = listOf(
            "በውዳሴ ማርያምና በስንክሳር የተስተካከለ፣ በአንድ መስመር የተቀናጀ እና የሚንሸራሸር የክፍል መምረጫ ባር።",
            "መልክአ ማርያም እና መልክአ ኢየሱስ በቀጥታ በውዳሴ ማርያም የንባብ ገጽ ውስጥ ተካተዋል።",
            "በቀላልና ውብ መልክ የተቀየሰ የግእዝና የአማርኛ መቀየሪያ ነጠላ አዝራር።",
            "በመልክአ መልክዕ ጸሎታት ውስጥ ትክክለኛ የግእዝ ስርዓተ ነጥቦች እና የቁጥር አሰካክ ተሟልተዋል።",
        ),
    ),
    ReleaseNote(
        version = "1.2.1",
        title = "Codebase refinement and performance optimizations",
        titleAm = "የኮድ ማፅዳት እና የአፈጻጸም ማሻሻያ",
        changes = listOf(
            "Removed unused legacy code scaffolding to streamline app footprint.",
            "Optimized numeric input parsing and regex caching across settings.",
        ),
        changesAm = listOf(
            "የመተግበሪያውን ቅልጥፍና ለመጨመር ያገለገሉ አላስፈላጊ ኮዶች ተወግደዋል።",
            "በቅንብሮች ውስጥ የቁጥር ግብዓት ትንተና እና ማህደረ-ትውስታ አጠቃቀም ተሻሽሏል።",
        ),
    ),
    ReleaseNote(
        version = "1.2.0",
        title = "Bilingual Sinksar across all 366 days",
        titleAm = "የተሟላ የ፫፻፷፮ ቀናት ስንክሳር በአማርኛና በግእዝ",
        changes = listOf(
            "Complete aligned bilingual Sinksar across all 366 days of the Ethiopian year in both Amharic and Ge'ez.",
            "Commemorations with numbered narrative paragraphs, Arke salutations, and liturgical rubrication.",
            "Integrated into the home lectionary and library with full search support and bookmarks.",
        ),
        changesAm = listOf(
            "የተሟላ የ፫፻፷፮ቱ ቀናት ስንክሳር በአማርኛና በግእዝ ትይዩ እትሞች።",
            "በቁጥር የተከፋፈሉ ታሪኮች፣ አርኬዎች፣ እና የቀይ ቀለም ስሞች ያካተተ የተሟላ የንባብ ገጽ።",
            "በመነሻ ገጽ፣ በቤተ መጻሕፍት፣ በዕለታዊ ፍለጋ እና በዕልባቶች የተዋሃደ።",
        ),
    ),
    ReleaseNote(
        version = "1.0.0",
        title = "Official Google Play release",
        titleAm = "የመጀመሪያው ይፋዊ የGoogle Play እትም",
        changes = listOf(
            "Complete liturgical corpus: 32 canonical Melkea hymns, 25-office Seatat (Horologium) with speaker roles, and 181 Mahlet feast orders.",
            "Canonical scriptures: Full 81-book Ethiopian Orthodox Bible, complete Psalter (መዝሙረ ዳዊት), and liturgical calendar lectionary (ግጻዌ).",
            "Refined liturgical reader: rubrication in traditional red ink, speaker indicators, anatomical focus kickers, custom Ge'ez typography, and offline prayers.",
            "Optimized for Android 16 (targetSdk 36): built on the latest APIs for security, battery life, and performance.",
            "Google Play readiness: in-app privacy policy access, rating and feedback options, and notification management.",
        ),
        changesAm = listOf(
            "የተሟላ የጸሎትና የምስጋና ሥርዓት፦ ፴፪ቱ መልክአ መልክዕ፣ ፳፭ቱ የሰዓታት ቢጋር ከአንባቢና መላሽ ድምፅ ጋር፣ እንዲሁም ፩፻፹፩ የበዓላት ማኅሌት ሥርዓት።",
            "ቀኖናዊ ቅዱሳት መጻሕፍት፦ ፹፩ዱ መጽሐፍ ቅዱስ፣ ሙሉ መዝሙረ ዳዊት፣ እና ዓመታዊው የንባብ ግጻዌ።",
            "የተዋበ የንባብ ገጽ፦ ባህላዊ የቀይ ቀለም ጽሕፈት (ቀይ ጽሑፍ)፣ የስምሪት አመልካቾች፣ ግዕዝ ፊደላትና ከመስመር ውጭ የሚሠራ።",
            "ለአንድሮይድ 16 (targetSdk 36) የተዘጋጀ፦ ለአዳዲስ ስልኮች ፍጥነት፣ የባትሪ ቆጣቢነትና ደህንነት የተሻሻለ።",
            "የGoogle Play ዝግጁነት፦ የግላዊነት ፖሊሲ፣ ደረጃ የመስጠትና ግብረመልስ አማራጮች።",
        ),
    ),
)

/** “፩.፲.፩” in Amharic, “1.10.1” in English; a closing zero is left off. */
internal fun versionLabel(version: String, amharic: Boolean): String =
    version.split('.').let { if (it.size > 2 && it.last() == "0") it.dropLast(1) else it }
        .joinToString(".") { part -> if (amharic) part.toIntOrNull()?.takeIf { it > 0 }?.let(::geezNumeral) ?: part else part }

/** Older than 1.8: kept, but behind one row. */
private fun isOld(version: String): Boolean =
    version.split('.').map { it.toInt() }.let { (major, minor) -> major == 1 && minor < 8 }

/** This version first, with the page that opened after the update; the ones before it fold to a line each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogScreen(onBack: () -> Unit, onOpenTour: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val current = releaseHistory.first()
    val toured by produceState(false) { value = TourRepository.content(context).tours.any { it.version == current.version } }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var older by rememberSaveable { mutableStateOf(false) }
    val (old, recent) = remember { releaseHistory.drop(1).partition { isOld(it.version) } }

    fun LazyListScope.fold(releases: List<ReleaseNote>) = items(releases.size, key = { releases[it].version }) { i ->
        val release = releases[i]
        val open = opened == release.version
        GroupedRow(first = i == 0, last = i == releases.lastIndex) {
            ListRow(
                if (s.isAmharic) release.titleAm else release.title,
                Modifier.heightIn(min = 56.dp).semantics { stateDescription = if (open) s.expandedLabel else s.collapsedLabel },
                subtitle = versionLabel(release.version, s.isAmharic),
                onClick = { opened = if (open) null else release.version },
            ) {
                Icon(
                    if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.medium),
                )
            }
            if (open) Changes(release, Modifier.padding(bottom = Spacing.md))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.whatsNew, onBack = onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "current") {
                LeadCard(
                    kicker = s.releaseNow(versionLabel(current.version, s.isAmharic)),
                    title = if (s.isAmharic) current.titleAm else current.title,
                    modifier = Modifier.padding(top = Spacing.xs),
                    button = s.seeReleases.takeIf { toured },
                    onClick = onOpenTour.takeIf { toured },
                )
                SinqCard(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xl)) { Changes(current) }
            }
            fold(recent)
            item(key = "older") {
                CollapsibleHeader(s.olderReleases, older, { older = !older }, Modifier.padding(top = Spacing.lg))
            }
            if (older) fold(old)
        }
    }
}

@Composable
private fun Changes(release: ReleaseNote, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        (if (s.isAmharic) release.changesAm else release.changes).forEach { change ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("·", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                Text(change, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.inReadingFont(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
