package com.ling.notes_android.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure-Kotlin [MarkdownParser]: block syntax, inline syntax, nesting,
 * escapes, malformed input and adversarial / oversized inputs.
 */
class MarkdownParserTest {

    // -- helpers ---------------------------------------------------------------------------

    private fun parse(markdown: String): List<MarkdownBlock> = MarkdownParser.parse(markdown)

    private fun inline(text: String): List<MarkdownInline> = MarkdownParser.parseInline(text)

    private fun text(value: String): MarkdownInline = MarkdownInline.Text(value)
    private fun strong(vararg children: MarkdownInline): MarkdownInline = MarkdownInline.Strong(children.toList())
    private fun em(vararg children: MarkdownInline): MarkdownInline = MarkdownInline.Emphasis(children.toList())
    private fun strike(vararg children: MarkdownInline): MarkdownInline = MarkdownInline.Strikethrough(children.toList())
    private fun code(value: String): MarkdownInline = MarkdownInline.Code(value)
    private fun link(children: List<MarkdownInline>, url: String, title: String? = null): MarkdownInline = MarkdownInline.Link(children, url, title)
    private fun image(alt: String, url: String, title: String? = null): MarkdownInline = MarkdownInline.Image(alt, url, title)
    private fun paragraph(vararg inlines: MarkdownInline): MarkdownBlock = MarkdownBlock.Paragraph(inlines.toList())
    private fun heading(level: Int, vararg inlines: MarkdownInline): MarkdownBlock = MarkdownBlock.Heading(level, inlines.toList())
    private fun item(vararg blocks: MarkdownBlock, task: MarkdownTaskState? = null): MarkdownListItem = MarkdownListItem(blocks.toList(), task)
    private fun ulist(vararg items: MarkdownListItem): MarkdownBlock = MarkdownBlock.ListBlock(false, 1, items.toList())
    private fun olist(start: Int, vararg items: MarkdownListItem): MarkdownBlock = MarkdownBlock.ListBlock(true, start, items.toList())
    private val soft: MarkdownInline = MarkdownInline.SoftBreak
    private val hard: MarkdownInline = MarkdownInline.HardBreak

    // -- empty input & normalization --------------------------------------------------------

    @Test
    fun emptyAndWhitespaceOnlyInputProduceNoBlocks() {
        assertTrue(parse("").isEmpty())
        assertTrue(parse("   ").isEmpty())
        assertTrue(parse("\n\n\t\n").isEmpty())
        assertTrue(inline("").isEmpty())
    }

    @Test
    fun bomAndCrlfLineEndingsAreNormalized() {
        val markdown = "\uFEFF# 标题\r\n\r\n段落一\r\n段落二\r\n"
        assertEquals(
            listOf(
                heading(1, text("标题")),
                paragraph(text("段落一"), soft, text("段落二")),
            ),
            parse(markdown),
        )
    }

    // -- headings ---------------------------------------------------------------------------

    @Test
    fun atxHeadingsSupportAllSixLevels() {
        val markdown = (1..6).joinToString("\n") { level -> "#".repeat(level) + " 标题" + level }
        val blocks = parse(markdown)
        assertEquals(6, blocks.size)
        blocks.forEachIndexed { index, block ->
            val heading = block as MarkdownBlock.Heading
            assertEquals(index + 1, heading.level)
            assertEquals(listOf(text("标题" + (index + 1))), heading.inlines)
        }
    }

    @Test
    fun headingRequiresSpaceAndStripsClosingHashes() {
        assertEquals(listOf(paragraph(text("#无空格"))), parse("#无空格"))
        assertEquals(listOf(paragraph(text("####### 七级"))), parse("####### 七级"))
        assertEquals(listOf(heading(1, text("标题"))), parse("# 标题 #"))
        assertEquals(listOf(heading(2, text("标题"))), parse("## 标题 ###  "))
        assertEquals(listOf(heading(1, text("C#"))), parse("# C#"))
        assertEquals(listOf(heading(1)), parse("#"))
        assertEquals(listOf(heading(3, text("缩进标题"))), parse("  ### 缩进标题"))
        assertEquals(listOf(paragraph(text("# 四空格不是标题"))), parse("    # 四空格不是标题"))
    }

    @Test
    fun headingRendersInlineFormatting() {
        assertEquals(
            listOf(
                heading(
                    2,
                    text("带 "),
                    strong(text("粗体")),
                    text(" 与 "),
                    code("code"),
                ),
            ),
            parse("## 带 **粗体** 与 `code`"),
        )
    }

    // -- paragraphs & line breaks -----------------------------------------------------------

    @Test
    fun softAndHardLineBreaks() {
        assertEquals(listOf(text("第一行"), soft, text("第二行")), inline("第一行\n第二行"))
        assertEquals(listOf(text("硬换行"), hard, text("第二行")), inline("硬换行  \n第二行"))
        assertEquals(listOf(text("反斜杠硬换行"), hard, text("第二行")), inline("反斜杠硬换行\\\n第二行"))
        assertEquals(listOf(text("行一"), soft, text("行二")), inline("行一 \n行二"))
    }

    @Test
    fun paragraphsAreSeparatedByBlankLinesAndSupportContinuation() {
        assertEquals(
            listOf(paragraph(text("第一段")), paragraph(text("第二段")), paragraph(text("第三段"))),
            parse("第一段\n\n第二段\n\n\n第三段"),
        )
        assertEquals(
            listOf(paragraph(text("第一行"), soft, text("第二行"), soft, text("第三行"))),
            parse("第一行\n第二行\n第三行"),
        )
    }

    @Test
    fun blockConstructsInterruptParagraphs() {
        assertEquals(
            listOf(paragraph(text("段落")), heading(1, text("标题"))),
            parse("段落\n# 标题"),
        )
        assertEquals(
            listOf(paragraph(text("段落")), ulist(item(paragraph(text("列表项"))))),
            parse("段落\n- 列表项"),
        )
        assertEquals(
            listOf(paragraph(text("段落")), MarkdownBlock.BlockQuote(listOf(paragraph(text("引用"))))),
            parse("段落\n> 引用"),
        )
        assertEquals(
            listOf(paragraph(text("段落")), MarkdownBlock.CodeBlock(null, "code")),
            parse("段落\n```\ncode\n```"),
        )
    }

    @Test
    fun orderedListOnlyInterruptsParagraphWhenItStartsAtOne() {
        assertEquals(
            listOf(paragraph(text("段落"), soft, text("2. 仍是段落"))),
            parse("段落\n2. 仍是段落"),
        )
        assertEquals(
            listOf(paragraph(text("段落")), olist(1, item(paragraph(text("第一项"))))),
            parse("段落\n1. 第一项"),
        )
    }

    // -- lists ------------------------------------------------------------------------------

    @Test
    fun unorderedListsSupportDashStarAndPlus() {
        assertEquals(
            listOf(ulist(item(paragraph(text("苹果"))), item(paragraph(text("香蕉"))))),
            parse("- 苹果\n- 香蕉"),
        )
        assertEquals(
            listOf(
                ulist(item(paragraph(text("苹果")))),
                ulist(item(paragraph(text("香蕉")))),
                ulist(item(paragraph(text("橙子")))),
            ),
            parse("* 苹果\n+ 香蕉\n- 橙子"),
        )
    }

    @Test
    fun orderedListsKeepStartNumberAndSequence() {
        assertEquals(
            listOf(
                olist(
                    3,
                    item(paragraph(text("第三"))),
                    item(paragraph(text("第四"))),
                    item(paragraph(text("第五"))),
                ),
            ),
            parse("3. 第三\n4. 第四\n5. 第五"),
        )
        assertEquals(
            listOf(olist(10, item(paragraph(text("十"))), item(paragraph(text("十一"))))),
            parse("10. 十\n11. 十一"),
        )
    }

    @Test
    fun nestedUnorderedList() {
        assertEquals(
            listOf(
                ulist(
                    item(
                        paragraph(text("外层")),
                        ulist(
                            item(paragraph(text("内层 A"))),
                            item(paragraph(text("内层 B"))),
                        ),
                    ),
                    item(paragraph(text("第二个外层"))),
                ),
            ),
            parse("- 外层\n  - 内层 A\n  - 内层 B\n- 第二个外层"),
        )
    }

    @Test
    fun nestedListWithFourSpaceIndent() {
        assertEquals(
            listOf(
                ulist(
                    item(
                        paragraph(text("外层")),
                        ulist(item(paragraph(text("内层 A"))), item(paragraph(text("内层 B")))),
                    ),
                ),
            ),
            parse("- 外层\n    - 内层 A\n    - 内层 B"),
        )
    }

    @Test
    fun orderedListCanNestInsideUnorderedItem() {
        assertEquals(
            listOf(
                ulist(
                    item(
                        paragraph(text("第一步")),
                        olist(
                            1,
                            item(paragraph(text("子步骤一"))),
                            item(paragraph(text("子步骤二"))),
                        ),
                    ),
                ),
            ),
            parse("- 第一步\n  1. 子步骤一\n  2. 子步骤二"),
        )
    }

    @Test
    fun multiLineListItemsJoinParagraphsAndSupportLazyContinuation() {
        assertEquals(
            listOf(
                ulist(
                    item(paragraph(text("第一行"), soft, text("第二行"))),
                    item(paragraph(text("第二个"))),
                ),
            ),
            parse("- 第一行\n  第二行\n- 第二个"),
        )
        assertEquals(
            listOf(
                ulist(
                    item(paragraph(text("第一行"), soft, text("续行"))),
                    item(paragraph(text("第二个"))),
                ),
            ),
            parse("- 第一行\n续行\n- 第二个"),
        )
    }

    @Test
    fun listItemsCanContainCodeFencesAndQuotes() {
        assertEquals(
            listOf(
                ulist(
                    item(
                        paragraph(text("项")),
                        MarkdownBlock.CodeBlock(null, "code"),
                        MarkdownBlock.BlockQuote(listOf(paragraph(text("引用")))),
                    ),
                ),
            ),
            parse("- 项\n  ```\n  code\n  ```\n  > 引用"),
        )
    }

    @Test
    fun listEndsAtUnindentedBlocksAndBlankLines() {
        assertEquals(
            listOf(ulist(item(paragraph(text("项一"))), item(paragraph(text("项二")))), paragraph(text("普通段落"))),
            parse("- 项一\n- 项二\n\n普通段落"),
        )
        assertEquals(
            listOf(ulist(item(paragraph(text("项")))), heading(1, text("标题"))),
            parse("- 项\n# 标题"),
        )
        // A blank line between sibling items keeps them in the same list.
        assertEquals(
            listOf(ulist(item(paragraph(text("甲"))), item(paragraph(text("乙"))))),
            parse("- 甲\n\n- 乙"),
        )
    }

    @Test
    fun emptyAndMarkerOnlyListItemsAreTolerated() {
        assertEquals(listOf(ulist(item())), parse("-"))
        assertEquals(listOf(ulist(item(), item())), parse("- \n- "))
        assertEquals(listOf(olist(1, item())), parse("1."))
        assertEquals(listOf(paragraph(text("-不是列表"))), parse("-不是列表"))
        assertEquals(listOf(paragraph(text("1.不是列表"))), parse("1.不是列表"))
    }

    // -- task lists -------------------------------------------------------------------------

    @Test
    fun taskListItemsRecognizeTodoAndDone() {
        assertEquals(
            listOf(
                ulist(
                    item(paragraph(text("待办事项")), task = MarkdownTaskState.TODO),
                    item(paragraph(text("已完成事项")), task = MarkdownTaskState.DONE),
                    item(paragraph(text("大写勾选")), task = MarkdownTaskState.DONE),
                    item(paragraph(text("普通事项"))),
                    item(task = MarkdownTaskState.TODO),
                    item(paragraph(text("[ ]没有空格"))),
                ),
            ),
            parse("- [ ] 待办事项\n- [x] 已完成事项\n- [X] 大写勾选\n- 普通事项\n- [ ]\n- [ ]没有空格"),
        )
    }

    @Test
    fun taskListItemsCanContainNestedTasks() {
        assertEquals(
            listOf(
                ulist(
                    item(
                        paragraph(text("父任务")),
                        ulist(
                            item(paragraph(text("子任务")), task = MarkdownTaskState.DONE),
                        ),
                        task = MarkdownTaskState.TODO,
                    ),
                ),
            ),
            parse("- [ ] 父任务\n  - [x] 子任务"),
        )
    }

    // -- thematic breaks --------------------------------------------------------------------

    @Test
    fun thematicBreaksSupportDashesStarsAndUnderscores() {
        assertEquals(
            listOf(
                MarkdownBlock.ThematicBreak('-'),
                MarkdownBlock.ThematicBreak('*'),
                MarkdownBlock.ThematicBreak('_'),
                MarkdownBlock.ThematicBreak('-'),
                MarkdownBlock.ThematicBreak('*'),
                MarkdownBlock.ThematicBreak('_'),
            ),
            parse("---\n***\n___\n- - -\n* * *\n_____"),
        )
        assertEquals(
            listOf(paragraph(text("文本")), MarkdownBlock.ThematicBreak('-'), paragraph(text("更多"))),
            parse("文本\n---\n更多"),
        )
        assertEquals(
            listOf(ulist(item(paragraph(text("列表项")))), MarkdownBlock.ThematicBreak('-')),
            parse("- 列表项\n---"),
        )
        assertEquals(listOf(paragraph(text("**"))), parse("**"))
    }

    // -- block quotes -----------------------------------------------------------------------

    @Test
    fun blockQuoteBasics() {
        assertEquals(
            listOf(
                MarkdownBlock.BlockQuote(
                    listOf(paragraph(text("引用第一行"), soft, text("引用第二行"))),
                ),
            ),
            parse("> 引用第一行\n> 引用第二行"),
        )
        assertEquals(
            listOf(
                MarkdownBlock.BlockQuote(listOf(paragraph(text("引用")))),
                paragraph(text("普通段落")),
            ),
            parse("> 引用\n普通段落"),
        )
        assertEquals(
            listOf(MarkdownBlock.BlockQuote(listOf(paragraph(text("缩进引用"))))),
            parse("  > 缩进引用"),
        )
    }

    @Test
    fun blockQuoteSupportsMultipleParagraphsAndNesting() {
        assertEquals(
            listOf(
                MarkdownBlock.BlockQuote(
                    listOf(
                        paragraph(text("第一段")),
                        paragraph(text("第二段")),
                        MarkdownBlock.BlockQuote(listOf(paragraph(text("嵌套引用")))),
                    ),
                ),
            ),
            parse("> 第一段\n>\n> 第二段\n>> 嵌套引用"),
        )
        assertEquals(
            listOf(MarkdownBlock.BlockQuote(listOf(paragraph(text("第一行"), soft, text("第二行"))))),
            parse("> 第一行\n> 第二行"),
        )
    }

    @Test
    fun blockQuoteCanContainListsAndCodeBlocks() {
        assertEquals(
            listOf(
                MarkdownBlock.BlockQuote(
                    listOf(
                        ulist(item(paragraph(text("项一"))), item(paragraph(text("项二")))),
                        MarkdownBlock.CodeBlock("kotlin", "val x = 1"),
                    ),
                ),
            ),
            parse("> - 项一\n> - 项二\n>\n> ```kotlin\n> val x = 1\n> ```"),
        )
    }

    // -- fenced code blocks -----------------------------------------------------------------

    @Test
    fun fencedCodeBlockWithLanguage() {
        assertEquals(
            listOf(MarkdownBlock.CodeBlock("kotlin", "val x = 1\nprintln(x)")),
            parse("```kotlin\nval x = 1\nprintln(x)\n```"),
        )
        assertEquals(
            listOf(MarkdownBlock.CodeBlock("kotlin", "x")),
            parse("```kotlin title=\"demo\"\nx\n```"),
        )
    }

    @Test
    fun fencedCodeBlockWithoutLanguageAndWithTildes() {
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "plain text")), parse("```\nplain text\n```"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "plain text")), parse("~~~\nplain text\n~~~"))
        assertEquals(listOf(MarkdownBlock.CodeBlock("python", "print(1)")), parse("~~~python\nprint(1)\n~~~"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "")), parse("```\n```"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "a")), parse("```\na\n`````"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "a\n\nb")), parse("```\na\n\nb\n```"))
    }

    @Test
    fun fencedCodeKeepsMarkdownLiteral() {
        assertEquals(
            listOf(MarkdownBlock.CodeBlock(null, "# 标题\n**粗体**\n- 列表\n> 引用")),
            parse("```\n# 标题\n**粗体**\n- 列表\n> 引用\n```"),
        )
    }

    @Test
    fun unclosedFenceExtendsToEndOfDocument() {
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "line1\nline2")), parse("```\nline1\nline2"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "")), parse("```"))
        assertEquals(
            listOf(MarkdownBlock.CodeBlock("js", "a\nb\n# not heading")),
            parse("```js\na\nb\n# not heading"),
        )
    }

    @Test
    fun longerFencesAndIndentedFencesAreHandled() {
        assertEquals(
            listOf(MarkdownBlock.CodeBlock(null, "```\ninner\n```")),
            parse("````\n```\ninner\n```\n````"),
        )
        assertEquals(
            listOf(MarkdownBlock.CodeBlock(null, "code line")),
            parse("  ```\n  code line\n  ```"),
        )
    }

    // -- inline emphasis / code -------------------------------------------------------------

    @Test
    fun boldItalicAndStrikethrough() {
        assertEquals(listOf(strong(text("粗体"))), inline("**粗体**"))
        assertEquals(listOf(strong(text("粗体"))), inline("__粗体__"))
        assertEquals(listOf(em(text("斜体"))), inline("*斜体*"))
        assertEquals(listOf(em(text("斜体"))), inline("_斜体_"))
        assertEquals(listOf(strike(text("删除"))), inline("~~删除~~"))
        assertEquals(listOf(strike(strong(text("粗体删除")))), inline("~~**粗体删除**~~"))
        assertEquals(
            listOf(strong(text("粗体")), text(" 和 "), em(text("斜体")), text(" 与 "), strike(text("删除"))),
            inline("**粗体** 和 *斜体* 与 ~~删除~~"),
        )
    }

    @Test
    fun nestedEmphasisCombinations() {
        assertEquals(listOf(strong(text("粗体 "), em(text("斜体")))), inline("**粗体 *斜体***"))
        assertEquals(listOf(em(text("斜体 "), strong(text("粗体")))), inline("*斜体 **粗体***"))
        assertEquals(listOf(em(strong(text("粗斜体")))), inline("***粗斜体***"))
        assertEquals(listOf(em(strong(text("粗斜体")))), inline("___粗斜体___"))
        assertEquals(listOf(strike(strong(text("粗体删除")))), inline("~~**粗体删除**~~"))
        assertEquals(listOf(strong(strike(text("删除粗体")))), inline("**~~删除粗体~~**"))
        assertEquals(listOf(strong(text("外层 "), em(text("内层"))), text(" 后")), inline("**外层 *内层*** 后"))
    }

    @Test
    fun underscoresInsideWordsAreNotEmphasis() {
        assertEquals(listOf(text("snake_case_name")), inline("snake_case_name"))
        assertEquals(listOf(text("foo_bar_baz")), inline("foo_bar_baz"))
        assertEquals(listOf(text("a_b_c")), inline("a_b_c"))
        assertEquals(listOf(em(text("斜体"))), inline("_斜体_"))
        assertEquals(listOf(strong(text("加粗"))), inline("__加粗__"))
        assertEquals(listOf(text("a * b * c")), inline("a * b * c"))
    }

    @Test
    fun strikethroughRequiresADoubleTilde() {
        assertEquals(listOf(text("~单个~")), inline("~单个~"))
        assertEquals(listOf(strike(text("两个"))), inline("~~两个~~"))
        assertEquals(listOf(text("a ~~ b ~~ c")), inline("a ~~ b ~~ c"))
    }

    @Test
    fun inlineCodeSpans() {
        assertEquals(listOf(code("code")), inline("`code`"))
        assertEquals(listOf(code("a * b * c")), inline("`a * b * c`"))
        assertEquals(listOf(code("a ` b")), inline("``a ` b``"))
        assertEquals(listOf(code("带空格")), inline("` 带空格 `"))
        assertEquals(listOf(code("空")), inline("``空``"))
        assertEquals(listOf(text("未闭合 `code")), inline("未闭合 `code"))
        assertEquals(listOf(text("`")), inline("`"))
        assertEquals(listOf(text("文字 "), code("x"), text(" 结尾")), inline("文字 `x` 结尾"))
        assertEquals(listOf(strong(text("粗体内含 "), code("代码"))), inline("**粗体内含 `代码`**"))
    }

    // -- links & images ---------------------------------------------------------------------

    @Test
    fun links() {
        assertEquals(listOf(link(listOf(text("墨记")), "https://example.com")), inline("[墨记](https://example.com)"))
        assertEquals(
            listOf(text("访问 "), link(listOf(text("墨记")), "https://example.com"), text(" 了解更多")),
            inline("访问 [墨记](https://example.com) 了解更多"),
        )
        assertEquals(
            listOf(link(listOf(text("链接")), "https://example.com", "标题")),
            inline("[链接](https://example.com \"标题\")"),
        )
        assertEquals(
            listOf(link(listOf(text("链接")), "https://example.com", "单引号标题")),
            inline("[链接](https://example.com '单引号标题')"),
        )
        assertEquals(
            listOf(link(listOf(text("链接")), "https://example.com", "括号标题")),
            inline("[链接](https://example.com (括号标题))"),
        )
    }

    @Test
    fun linksWithParenthesesAngleBracketsAndFormatting() {
        assertEquals(
            listOf(link(listOf(strong(text("粗体")), text(" 链接")), "https://example.com/a_(b)", "标题")),
            inline("[**粗体** 链接](https://example.com/a_(b) \"标题\")"),
        )
        assertEquals(
            listOf(link(listOf(text("链接")), "https://example.com/a b")),
            inline("[链接](<https://example.com/a b>)"),
        )
        assertEquals(listOf(link(listOf(text("链接")), "")), inline("[链接]()"))
        assertEquals(listOf(link(listOf(text("链接")), "https://example.com")), inline("[链接](  https://example.com  )"))
        assertEquals(
            listOf(link(listOf(text("链接")), "https://example.com/(x)")),
            inline("[链接](https://example.com/\\(x\\))"),
        )
    }

    @Test
    fun nestedLinkInsideLabelIsParsed() {
        assertEquals(
            listOf(
                link(
                    listOf(text("外层 "), link(listOf(text("内层")), "https://inner.example")),
                    "https://outer.example",
                ),
            ),
            inline("[外层 [内层](https://inner.example)](https://outer.example)"),
        )
        assertEquals(
            listOf(text("[a "), link(listOf(text("b")), "https://b.example")),
            inline("[a [b](https://b.example)"),
        )
    }

    @Test
    fun malformedLinksDegradeToLiteralText() {
        assertEquals(listOf(text("[不是链接]")), inline("[不是链接]"))
        assertEquals(listOf(text("[文本](没闭合")), inline("[文本](没闭合"))
        assertEquals(listOf(text("[链接](https://a.example \"未闭合)")), inline("[链接](https://a.example \"未闭合)"))
        assertEquals(listOf(text("![图](")), inline("![图]("))
        assertEquals(listOf(text("[未闭合链接](")), inline("[未闭合链接]("))
        assertEquals(listOf(link(emptyList(), "")), inline("[]()"))
    }

    @Test
    fun images() {
        assertEquals(
            listOf(image("图片说明", "https://example.com/a.png")),
            inline("![图片说明](https://example.com/a.png)"),
        )
        assertEquals(
            listOf(image("图 说明", "https://example.com/a.png", "标题")),
            inline("![图 *说明*](https://example.com/a.png \"标题\")"),
        )
        assertEquals(
            listOf(text("文字 "), image("alt", "https://x.example/a.png"), text(" 后面")),
            inline("文字 ![alt](https://x.example/a.png) 后面"),
        )
        assertEquals(listOf(image("", "https://x.example/a.png")), inline("![](https://x.example/a.png)"))
        assertEquals(
            listOf(link(listOf(image("图", "https://x.example/a.png")), "https://example.com")),
            inline("[![图](https://x.example/a.png)](https://example.com)"),
        )
    }

    // -- escapes ----------------------------------------------------------------------------

    @Test
    fun backslashEscapesInlineMarkers() {
        assertEquals(listOf(text("*不是斜体*")), inline("\\*不是斜体\\*"))
        assertEquals(listOf(text("`不是代码`")), inline("\\`不是代码\\`"))
        assertEquals(listOf(text("[不是链接](https://a.example)")), inline("\\[不是链接](https://a.example)"))
        assertEquals(listOf(text("~~不是删除~~")), inline("\\~\\~不是删除\\~\\~"))
        assertEquals(listOf(text("\\反斜杠")), inline("\\\\反斜杠"))
        assertEquals(listOf(text("\\a 保留斜杠")), inline("\\a 保留斜杠"))
        assertEquals(listOf(text("行尾反斜杠\\")), inline("行尾反斜杠\\"))
        assertEquals(listOf(text("**a** 加粗")), inline("\\*\\*a\\*\\* 加粗"))
    }

    @Test
    fun escapedBlockMarkersDoNotStartBlocks() {
        assertEquals(listOf(paragraph(text("# 不是标题"))), parse("\\# 不是标题"))
        assertEquals(listOf(paragraph(text("- 不是列表"))), parse("\\- 不是列表"))
        assertEquals(listOf(paragraph(text("> 不是引用"))), parse("\\> 不是引用"))
        assertEquals(listOf(paragraph(text("```不是代码"))), parse("\\`\\`\\`不是代码"))
    }

    // -- integration-ish document -----------------------------------------------------------

    @Test
    fun mixedDocumentParsesIntoExpectedStructure() {
        val markdown = listOf(
            "# 标题",
            "",
            "第一段 **粗体** 与 *斜体*  ",
            "第二行 [链接](https://example.com)。",
            "",
            "> 引用中的 `代码`",
            "",
            "- [ ] 待办",
            "- [x] 已完成",
            "  - 子项",
            "",
            "1. 第一",
            "2. 第二",
            "",
            "```kotlin",
            "val x = 1",
            "```",
            "",
            "---",
        ).joinToString("\n")
        val blocks = parse(markdown)
        assertEquals(7, blocks.size)
        assertEquals(heading(1, text("标题")), blocks[0])
        assertEquals(
            paragraph(
                text("第一段 "),
                strong(text("粗体")),
                text(" 与 "),
                em(text("斜体")),
                hard,
                text("第二行 "),
                link(listOf(text("链接")), "https://example.com"),
                text("。"),
            ),
            blocks[1],
        )
        val quote = blocks[2] as MarkdownBlock.BlockQuote
        assertEquals(listOf(paragraph(text("引用中的 "), code("代码"))), quote.blocks)
        val tasks = blocks[3] as MarkdownBlock.ListBlock
        assertEquals(false, tasks.ordered)
        assertEquals(2, tasks.items.size)
        assertEquals(MarkdownTaskState.TODO, tasks.items[0].taskState)
        assertEquals(listOf(paragraph(text("待办"))), tasks.items[0].blocks)
        assertEquals(MarkdownTaskState.DONE, tasks.items[1].taskState)
        assertEquals(paragraph(text("已完成")), tasks.items[1].blocks[0])
        val nested = tasks.items[1].blocks[1] as MarkdownBlock.ListBlock
        assertEquals(listOf(item(paragraph(text("子项")))), nested.items)
        val ordered = blocks[4] as MarkdownBlock.ListBlock
        assertEquals(true, ordered.ordered)
        assertEquals(1, ordered.startNumber)
        assertEquals(listOf(item(paragraph(text("第一"))), item(paragraph(text("第二")))), ordered.items)
        assertEquals(MarkdownBlock.CodeBlock("kotlin", "val x = 1"), blocks[5])
        assertEquals(MarkdownBlock.ThematicBreak('-'), blocks[6])
    }

    // -- plain text flattening --------------------------------------------------------------

    @Test
    fun plainTextRemovesMarkersAndFlattensBlocks() {
        val markdown = listOf(
            "# 标题",
            "",
            "**粗体** 和 `code`",
            "",
            "- 项一",
            "- [x] 项二",
            "",
            "> 引用",
            "",
            "```",
            "code()",
            "```",
            "",
            "---",
        ).joinToString("\n")
        assertEquals("标题\n粗体 和 code\n项一\n项二\n引用\ncode()", MarkdownParser.plainText(markdown))
        assertEquals("", MarkdownParser.plainText(""))
        assertEquals("图片 说明", MarkdownParser.plainText("![图片 说明](https://example.com/a.png)"))
        assertEquals("a\nb", MarkdownParser.plainText("a  \nb"))
    }

    // -- robustness -------------------------------------------------------------------------

    @Test
    fun malformedUnclosedMarkersDegradeGracefully() {
        assertEquals(listOf(paragraph(text("**未闭合粗体"))), parse("**未闭合粗体"))
        assertEquals(listOf(paragraph(text("~~未闭合删除"))), parse("~~未闭合删除"))
        assertEquals(listOf(paragraph(text("未闭合 `代码"))), parse("未闭合 `代码"))
        assertEquals(listOf(paragraph(text("![未闭合图片]("))), parse("![未闭合图片]("))
        assertEquals(listOf(text("****")), inline("****"))
        assertEquals(listOf(paragraph(text("__"))), parse("__"))
        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "")), parse("```"))
        assertEquals(listOf(MarkdownBlock.BlockQuote(emptyList())), parse(">"))
        assertEquals(listOf(paragraph(text("[链接](https://a.example \"未闭合)"))), parse("[链接](https://a.example \"未闭合)"))
    }

    @Test(timeout = 15_000)
    fun veryLongLinesAndHugeMarkerRunsDoNotCrash() {
        val long = "很长的文本".repeat(20_000)
        val blocks = parse(long)
        assertEquals(1, blocks.size)
        val paragraph = blocks.single() as MarkdownBlock.Paragraph
        assertEquals(listOf(text(long)), paragraph.inlines)

        val stars = "*".repeat(20_000)
        assertEquals(1, parse(stars).size)

        val messy = "a * b _ c ~ d ` e [ f ]( g ! h ".repeat(2_000)
        assertEquals(1, parse(messy).size)
    }

    @Test(timeout = 15_000)
    fun pathologicalBracketsAndMarkerRunsAreBounded() {
        val unbalanced = "[".repeat(8_000) + "文字" + "]".repeat(8_000)
        assertTrue(parse(unbalanced).isNotEmpty())

        val unfinished = "[".repeat(20_000) + "链接"
        assertTrue(parse(unfinished).isNotEmpty())

        val nestedLinks = "[a ".repeat(1_500) + "x" + "](https://e.example)".repeat(1_500)
        assertTrue(parse(nestedLinks).isNotEmpty())

        val mixedMarkers = "*_~".repeat(5_000) + "文字"
        assertTrue(parse(mixedMarkers).isNotEmpty())
    }

    @Test(timeout = 15_000)
    fun deepNestingIsBoundedInsteadOfOverflowingTheStack() {
        val deepQuote = ">".repeat(300) + " 深层引用"
        assertTrue(parse(deepQuote).isNotEmpty())

        val deepList = (0 until 80).joinToString("\n") { depth -> "  ".repeat(depth) + "- 第" + depth + "层" }
        assertTrue(parse(deepList).isNotEmpty())

        val nestedEmphasis = "*a ".repeat(2_000) + "*".repeat(2_000)
        assertTrue(parse(nestedEmphasis).isNotEmpty())
        assertTrue(MarkdownParser.plainText(nestedEmphasis).isNotEmpty())

        val nestedStrong = "**a ".repeat(500) + "**".repeat(500)
        assertNotNull(parse(nestedStrong))
        assertTrue(MarkdownParser.plainText(nestedStrong).isNotEmpty())
    }
}
