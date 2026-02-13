package com.risk.analyzer.git

import com.intellij.openapi.project.Project
import com.intellij.psi.*
import com.intellij.psi.util.PsiTreeUtil
import com.risk.analyzer.model.ChangeType
import com.risk.analyzer.model.MethodChange

/**
 * 方法级变更提取器
 * 从文件变更中提取方法级的变更信息
 */
class MethodChangeExtractor(private val project: Project) {

    private val psiFileFactory = PsiFileFactory.getInstance(project)

    /**
     * 从文件内容中提取所有方法
     */
    fun extractMethods(content: String, fileName: String): List<MethodInfo> {
        val methods = mutableListOf<MethodInfo>()

        try {
            val psiFile = psiFileFactory.createFileFromText(fileName, content) as? PsiJavaFile
                ?: return emptyList()

            psiFile.classes.forEach { psiClass ->
                psiClass.methods.forEach { method ->
                    methods.add(MethodInfo(
                        methodName = method.name,
                        className = psiClass.name ?: "",
                        signature = getMethodSignature(method),
                        startLine = getLineNumber(method),
                        endLine = getEndLineNumber(method),
                        content = method.text
                    ))
                }
            }
        } catch (e: Exception) {
            println("Error extracting methods: ${e.message}")
        }

        return methods
    }

    /**
     * 比较两个版本的方法，识别变更
     */
    fun compareMethods(
        oldMethods: List<MethodInfo>,
        newMethods: List<MethodInfo>
    ): List<MethodChange> {
        val changes = mutableListOf<MethodChange>()
        val oldMethodMap = oldMethods.associateBy { "${it.className}.${it.methodName}" }
        val newMethodMap = newMethods.associateBy { "${it.className}.${it.methodName}" }

        // 检测新增和修改的方法
        newMethodMap.forEach { (key, newMethod) ->
            val oldMethod = oldMethodMap[key]
            if (oldMethod == null) {
                // 新增的方法
                changes.add(MethodChange(
                    methodName = newMethod.methodName,
                    className = newMethod.className,
                    signature = newMethod.signature,
                    startLine = newMethod.startLine,
                    endLine = newMethod.endLine,
                    changeType = ChangeType.ADDED,
                    newContent = newMethod.content
                ))
            } else if (oldMethod.content != newMethod.content) {
                // 修改的方法
                changes.add(MethodChange(
                    methodName = newMethod.methodName,
                    className = newMethod.className,
                    signature = newMethod.signature,
                    startLine = newMethod.startLine,
                    endLine = newMethod.endLine,
                    changeType = ChangeType.MODIFIED,
                    oldContent = oldMethod.content,
                    newContent = newMethod.content
                ))
            }
        }

        // 检测删除的方法
        oldMethodMap.forEach { (key, oldMethod) ->
            if (!newMethodMap.containsKey(key)) {
                changes.add(MethodChange(
                    methodName = oldMethod.methodName,
                    className = oldMethod.className,
                    signature = oldMethod.signature,
                    startLine = oldMethod.startLine,
                    endLine = oldMethod.endLine,
                    changeType = ChangeType.DELETED,
                    oldContent = oldMethod.content
                ))
            }
        }

        return changes
    }

    /**
     * 获取方法签名
     */
    private fun getMethodSignature(method: PsiMethod): String {
        val builder = StringBuilder()
        builder.append(method.returnType?.presentableText ?: "void")
        builder.append(" ")
        builder.append(method.name)
        builder.append("(")
        builder.append(method.parameterList.parameters.joinToString(", ") {
            "${it.type.presentableText} ${it.name}"
        })
        builder.append(")")
        return builder.toString()
    }

    /**
     * 获取方法起始行号
     */
    private fun getLineNumber(method: PsiMethod): Int {
        val file = method.containingFile
        return file.viewProvider.document?.getLineNumber(method.textRange.startOffset)?.plus(1) ?: 1
    }

    /**
     * 获取方法结束行号
     */
    private fun getEndLineNumber(method: PsiMethod): Int {
        val file = method.containingFile
        return file.viewProvider.document?.getLineNumber(method.textRange.endOffset)?.plus(1) ?: 1
    }

    /**
     * 方法信息
     */
    data class MethodInfo(
        val methodName: String,
        val className: String,
        val signature: String,
        val startLine: Int,
        val endLine: Int,
        val content: String
    )
}
