package com.risk.analyzer.ui.panel

import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.ui.JBUI
import com.risk.analyzer.model.CheckCategory
import com.risk.analyzer.model.CheckSuggestion
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import javax.swing.*
import javax.swing.border.EmptyBorder

/**
 * 核对建议面板
 */
class SuggestionPanel : JPanel(BorderLayout()) {

    private val suggestionListPanel = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
    }

    private val suggestionCards = JPanel(CardLayout())
    private var suggestions: List<CheckSuggestion> = emptyList()

    init {
        setupUI()
    }

    private fun setupUI() {
        // 标题栏
        val titleBar = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            border = JBUI.Borders.empty(5)
            add(JBLabel("核对建议").apply {
                font = font.deriveFont(Font.BOLD, 13f)
            })
        }
        add(titleBar, BorderLayout.NORTH)

        // 建议列表面板
        val scrollPane = JBScrollPane(suggestionListPanel).apply {
            horizontalScrollBarPolicy = JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
            preferredSize = Dimension(400, 200)
        }
        add(scrollPane, BorderLayout.CENTER)
    }

    /**
     * 更新核对建议
     */
    fun updateSuggestions(newSuggestions: List<CheckSuggestion>) {
        suggestions = newSuggestions
        rebuildSuggestionList()
    }

    private fun rebuildSuggestionList() {
        suggestionListPanel.removeAll()

        if (suggestions.isEmpty()) {
            suggestionListPanel.add(JBLabel("暂无核对建议").apply {
                border = EmptyBorder(10, 10, 10, 10)
                foreground = JBColor.GRAY
            })
        } else {
            // 按类别分组
            suggestions.groupBy { it.category }.forEach { (category, categorySuggestions) ->
                // 类别标题
                suggestionListPanel.add(createCategoryHeader(category))
                // 建议列表
                categorySuggestions.forEach { suggestion ->
                    suggestionListPanel.add(createSuggestionItem(suggestion))
                }
                suggestionListPanel.add(Box.createVerticalStrut(10))
            }
        }

        suggestionListPanel.add(Box.createVerticalGlue())
        suggestionListPanel.revalidate()
        suggestionListPanel.repaint()
    }

    private fun createCategoryHeader(category: CheckCategory): JPanel {
        val categoryName = when (category) {
            CheckCategory.UPSTREAM -> "上游核对"
            CheckCategory.INTERNAL -> "内部核对"
            CheckCategory.UPSTREAM_DOWNSTREAM -> "上下游核对"
            CheckCategory.BYPASS -> "旁路核对"
            CheckCategory.CONSISTENCY -> "一致性核对"
            CheckCategory.CORRECTNESS -> "正确性核对"
        }

        return JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            border = JBUI.Borders.empty(5, 0)
            background = JBColor.PanelBackground

            add(JBLabel("■ $categoryName").apply {
                foreground = JBColor.BLUE
                font = font.deriveFont(Font.BOLD, 12f)
            })
        }
    }

    private fun createSuggestionItem(suggestion: CheckSuggestion): JPanel {
        return JPanel(BorderLayout()).apply {
            border = JBUI.Borders.empty(5, 10, 5, 10)
            maximumSize = Dimension(Integer.MAX_VALUE, 80)

            // 标题
            add(JBLabel(suggestion.title).apply {
                font = font.deriveFont(Font.PLAIN, 12f)
            }, BorderLayout.NORTH)

            // 描述
            val descLabel = JBLabel("<html><body style='width: 350px'>${suggestion.description}</body></html>").apply {
                foreground = JBColor.GRAY
                font = font.deriveFont(Font.PLAIN, 11f)
            }
            add(descLabel, BorderLayout.CENTER)

            // 检查点（如果有）
            if (suggestion.checkpoints.isNotEmpty()) {
                val checkpointsPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0)).apply {
                    suggestion.checkpoints.take(3).forEach { checkpoint ->
                        add(JLabel("• $checkpoint").apply {
                            font = font.deriveFont(Font.PLAIN, 10f)
                            foreground = JBColor.DARK_GRAY
                        })
                    }
                    if (suggestion.checkpoints.size > 3) {
                        add(JLabel("+${suggestion.checkpoints.size - 3}").apply {
                            foreground = JBColor.GRAY
                        })
                    }
                }
                add(checkpointsPanel, BorderLayout.SOUTH)
            }
        }
    }
}
