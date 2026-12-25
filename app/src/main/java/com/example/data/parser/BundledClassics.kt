package com.example.data.parser

import com.example.model.BookFormat
import com.example.model.ParsedBook
import com.example.model.ParsedChapter

object BundledClassics {

    fun getPublicDomainClassics(): List<ParsedBook> = listOf(
        daoDeJing(),
        renJianCiHua()
    )

    private fun daoDeJing(): ParsedBook {
        val chapters = listOf(
            ParsedChapter(
                index = 0,
                title = "第一章 · 道可道",
                paragraphs = listOf(
                    "道可道，非常道；名可名，非常名。",
                    "无名，天地之始；有名，万物之母。",
                    "故常无欲，以观其妙；常有欲，以观其徼。",
                    "此两者，同出而异名，同谓之玄。玄之又玄，众妙之门。"
                )
            ),
            ParsedChapter(
                index = 1,
                title = "第二章 · 天下皆知美之为美",
                paragraphs = listOf(
                    "天下皆知美之为美，斯恶已；皆知善之为善，斯不善已。",
                    "故有无相生，难易相成，长短相形，高下相倾，音声相和，前后相随。",
                    "是以圣人处无为之事，行不言之教。万物作焉而不辞，生而不有，为而不恃，功成而弗居。夫唯弗居，是以不去。"
                )
            ),
            ParsedChapter(
                index = 2,
                title = "第八章 · 上善若水",
                paragraphs = listOf(
                    "上善若水。水善利万物而不争，处众人之所恶，故几于道。",
                    "居善地，心善渊，与善仁，言善信，政善治，事善能，动善时。",
                    "夫唯不争，故无尤。"
                )
            ),
            ParsedChapter(
                index = 3,
                title = "第十一章 · 三十辐共一毂",
                paragraphs = listOf(
                    "三十辐共一毂，当其无，有车之用。",
                    "埏埴以为器，当其无，有器之用。",
                    "凿户牖以为室，当其无，有室之用。",
                    "故有之以为利，无之以为用。"
                )
            )
        )
        val signature = "classic_daodejing_v1".toByteArray()
        return ParsedBook(
            title = "道德经（精选诵读本）",
            author = "老子",
            format = BookFormat.TXT,
            coverBytes = null,
            chapters = chapters,
            fileHash = EbookParser.sha256Hex(signature)
        )
    }

    private fun renJianCiHua(): ParsedBook {
        val chapters = listOf(
            ParsedChapter(
                index = 0,
                title = "第一则 · 境界说",
                paragraphs = listOf(
                    "词以境界为最上。有境界，则自成高格，自有名句。五代北宋之词所以独绝者在此。",
                    "有造境，有写境，此理想与写实二派之所由分。然二者颇难分别。因大诗人所造之境，必合乎自然，所写之境，亦必邻于理想故也。",
                    "有有我之境，有无我之境。“泪眼问花花不语，乱红飞过秋千去。”“可堪孤馆闭春寒，杜鹃声里斜阳暮。”有我之境也。“采菊东篱下，悠然见南山。”“寒波澹澹起，白鸟悠悠下。”无我之境也。"
                )
            ),
            ParsedChapter(
                index = 1,
                title = "第二十六则 · 古今成大事业大学问者",
                paragraphs = listOf(
                    "古今之成大事业、大学问者，必经过三种之境界：“昨夜西风凋碧树。独上高楼，望尽天涯路。”此第一境也。",
                    "“衣带渐宽终不悔，为伊消得人憔悴。”此第二境也。",
                    "“众里寻他千百度，蓦然回首，那人却在，灯火阑珊处。”此第三境也。",
                    "此等语皆非大词人不能道。然遽以此意解释诸词，恐为晏欧诸公所不许也。"
                )
            ),
            ParsedChapter(
                index = 2,
                title = "第六十则 · 诗人对宇宙人生",
                paragraphs = listOf(
                    "诗人对宇宙人生，须入乎其内，又须出乎其外。",
                    "入乎其内，故能写之；出乎其外，故能观之。",
                    "入乎其内，故有生气；出乎其外，故有高致。"
                )
            )
        )
        val signature = "classic_renjiancihua_v1".toByteArray()
        return ParsedBook(
            title = "人间词话（经典诵读本）",
            author = "王国维",
            format = BookFormat.TXT,
            coverBytes = null,
            chapters = chapters,
            fileHash = EbookParser.sha256Hex(signature)
        )
    }
}
