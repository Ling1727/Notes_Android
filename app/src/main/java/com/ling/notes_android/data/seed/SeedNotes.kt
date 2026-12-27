package com.ling.notes_android.data.seed

import com.ling.notes_android.domain.model.Note

/**
 * The two sample notes written on the very first launch. The copy may be polished, but the
 * Markdown showcase elements must stay: headings, quote, bold, task list, nested lists, ordered
 * lists, inline code, strikethrough, a language-tagged code fence, a link and horizontal rules.
 */
object SeedNotes {
    const val WELCOME_ID = "welcome-to-moji"
    const val CHEATSHEET_ID = "markdown-cheatsheet"

    private const val WELCOME_TITLE = "欢迎来到墨记"
    private const val CHEATSHEET_TITLE = "Markdown 速查"

    /** The cheatsheet is stamped a few minutes earlier so the welcome note sorts first. */
    private const val CHEATSHEET_AGE_MILLIS = 5 * 60 * 1000L

    /** Builds both sample notes, stamped relative to the given clock value. */
    fun create(nowMillis: Long): List<Note> {
        val earlier = nowMillis - CHEATSHEET_AGE_MILLIS
        return listOf(
            Note(
                id = WELCOME_ID,
                title = WELCOME_TITLE,
                content = WELCOME_CONTENT,
                createdAt = nowMillis,
                updatedAt = nowMillis,
            ),
            Note(
                id = CHEATSHEET_ID,
                title = CHEATSHEET_TITLE,
                content = CHEATSHEET_CONTENT,
                createdAt = earlier,
                updatedAt = earlier,
            ),
        )
    }

    private val WELCOME_CONTENT: String = """
        > 把想法写下来，让笔记安静地留在你的设备上。

        **墨记** 是一款本地优先的 Markdown 笔记应用。你的每一篇笔记都会以 `.md` 文件保存在本机，离线也能随时书写和阅读。

        ## 三步开始

        - [ ] 点击右下角的 **+** 按钮，新建一篇笔记
        - [ ] 在编辑页用 Markdown 记录想法，再切到「预览」看看渲染效果
        - [ ] 打开右上角的 **⋮** 菜单，切换深浅外观、查看「关于墨记」，或前往「我的」检查同步服务

        ## 小提示

        - 笔记保存后会立即出现在首页，并按最近更新时间排序
        - 在「我的」里可以切换浅色 / 深色外观，也可以退出登录
        - 云端同步通道已经预留；在接入后端之前，所有内容只保存在这台设备上

        ---

        准备好了吗？点击 **+** 或「新建笔记」，写下第一条属于你的墨记。
    """.trimIndent()

    private val CHEATSHEET_CONTENT: String = """
        这份速查覆盖墨记最常用的 Markdown 语法，写笔记时随时回来看看。

        ## 标题与强调

        用 `#` 到 `######` 表示不同级别的标题。

        - **粗体**：用两个星号包裹
        - *斜体*：用一个星号包裹
        - ~~删除线~~：用两个波浪号包裹
        - `行内代码`：用反引号包裹

        ## 列表

        无序列表：

        - 苹果
        - 香蕉
          - 小香蕉（嵌套一层）
          - 大香蕉
        - 橙子

        有序列表：

        1. 先写下想法
        2. 再整理结构
        3. 最后回顾一遍

        待办清单：

        - [x] 安装墨记
        - [ ] 写下第一篇笔记
        - [ ] 把这份速查收藏起来

        ## 引用

        > 好的笔记不是一次写完的，而是慢慢长出来的。

        ## 代码块

        在三个反引号后面写上语言名称，就能得到带语言标注的代码块：

        ```kotlin
        fun greet(name: String): String {
            val message = "你好，" + name + "！"
            return message
        }
        ```

        ## 链接与分隔线

        访问 [Markdown 指南](https://www.markdownguide.org/) 了解更多语法。

        ---

        现在，试着用这些语法写一篇属于你的笔记吧。
    """.trimIndent()
}
