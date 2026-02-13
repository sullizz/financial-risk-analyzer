package com.risk.analyzer.parser

import com.intellij.openapi.project.Project
import com.intellij.psi.*
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.risk.analyzer.model.*

/**
 * Java 代码解析器
 * 基于 IntelliJ PSI 解析 Java 文件，识别金额字段、数据库操作、事务边界
 */
class JavaCodeParser(private val project: Project) {

    companion object {
        // 金额相关字段名关键词
        private val AMOUNT_KEYWORDS = listOf(
            "amount", "money", "price", "fee", "cost", "balance",
            "total", "sum", "payment", "refund", "transfer", "deposit",
            "withdraw", "credit", "debit", "capital", "profit", "loss",
            "金额", "余额", "价格", "费用", "成本", "支付", "退款", "转账"
        )

        // 账户相关字段名关键词
        private val ACCOUNT_KEYWORDS = listOf(
            "account", "accountId", "accountNo", "accountNumber",
            "账户", "账号"
        )

        // 库存相关字段名关键词
        private val INVENTORY_KEYWORDS = listOf(
            "stock", "inventory", "quantity", "qty", "count", "num",
            "stockNum", "inventoryCount", "availableStock",
            "库存", "数量"
        )

        // 事务相关注解
        private val TRANSACTION_ANNOTATIONS = listOf(
            "Transactional", "Transaction", "org.springframework.transaction.annotation.Transactional"
        )

        // 数据库操作注解
        private val DATABASE_ANNOTATIONS = listOf(
            "Select", "Insert", "Update", "Delete", "Mapper",
            "Repository", "Modifying", "Query"
        )
    }

    /**
     * 解析 Java 文件
     */
    fun parseFile(psiFile: PsiJavaFile): ParsedJavaFile {
        val financialOperations = mutableListOf<FinancialOperation>()
        val databaseOperations = mutableListOf<DatabaseOperationType>()
        var transactionInfo: TransactionInfo? = null

        psiFile.classes.forEach { psiClass ->
            // 解析类级别的信息
            val classTransaction = parseTransactionInfo(psiClass)
            if (classTransaction != null) {
                transactionInfo = classTransaction
            }

            // 解析字段
            psiClass.fields.forEach { field ->
                val operation = parseField(field, psiClass, psiFile)
                if (operation != null) {
                    financialOperations.add(operation)
                }
            }

            // 解析方法
            psiClass.methods.forEach { method ->
                // 解析方法级别的金融操作
                val methodOperations = parseMethod(method, psiClass, psiFile)
                financialOperations.addAll(methodOperations)

                // 解析方法级别的事务信息
                val methodTransaction = parseTransactionInfo(method)
                if (methodTransaction != null && transactionInfo == null) {
                    transactionInfo = methodTransaction
                }

                // 检测数据库操作
                val dbOps = detectDatabaseOperations(method)
                databaseOperations.addAll(dbOps)
            }
        }

        return ParsedJavaFile(
            filePath = psiFile.virtualFile?.path ?: "",
            className = psiFile.classes.firstOrNull()?.name ?: "",
            financialOperations = financialOperations,
            transactionInfo = transactionInfo,
            databaseOperations = databaseOperations
        )
    }

    /**
     * 解析字段，识别金融相关字段
     */
    private fun parseField(field: PsiField, psiClass: PsiClass, psiFile: PsiJavaFile): FinancialOperation? {
        val fieldName = field.name.lowercase()
        val fieldType = field.type.presentableText

        // 检查是否是金额字段
        val isAmountField = AMOUNT_KEYWORDS.any { fieldName.contains(it.lowercase()) } ||
                           fieldType.contains("BigDecimal") ||
                           fieldType.contains("Money")

        if (!isAmountField && !ACCOUNT_KEYWORDS.any { fieldName.contains(it.lowercase()) } &&
            !INVENTORY_KEYWORDS.any { fieldName.contains(it.lowercase()) }) {
            return null
        }

        val type = when {
            isAmountField -> FinancialType.AMOUNT
            ACCOUNT_KEYWORDS.any { fieldName.contains(it.lowercase()) } -> FinancialType.ACCOUNT
            else -> FinancialType.INVENTORY
        }

        val lineNumber = getLineNumber(field, psiFile)

        return FinancialOperation(
            type = type,
            name = field.name,
            className = psiClass.name ?: "",
            filePath = psiFile.virtualFile?.path ?: "",
            lineNumber = lineNumber,
            description = "字段: ${field.name} (${field.type.presentableText})",
            codeSnippet = field.text,
            isAmountField = isAmountField,
            precision = extractBigDecimalPrecision(field)
        )
    }

    /**
     * 解析方法，识别金融操作
     */
    private fun parseMethod(method: PsiMethod, psiClass: PsiClass, psiFile: PsiJavaFile): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()
        val methodName = method.name.lowercase()
        val lineNumber = getLineNumber(method, psiFile)

        // 检查方法名是否包含金融操作关键词
        val isAmountMethod = AMOUNT_KEYWORDS.any { methodName.contains(it.lowercase()) }
        val isAccountMethod = ACCOUNT_KEYWORDS.any { methodName.contains(it.lowercase()) }
        val isInventoryMethod = INVENTORY_KEYWORDS.any { methodName.contains(it.lowercase()) }

        if (isAmountMethod || isAccountMethod || isInventoryMethod) {
            val type = when {
                isAmountMethod -> FinancialType.AMOUNT
                isAccountMethod -> FinancialType.ACCOUNT
                else -> FinancialType.INVENTORY
            }

            // 检测数据库操作类型
            val dbOp = detectMethodDatabaseOperation(method)

            operations.add(FinancialOperation(
                type = type,
                name = method.name,
                className = psiClass.name ?: "",
                filePath = psiFile.virtualFile?.path ?: "",
                lineNumber = lineNumber,
                description = "方法: ${method.name}",
                codeSnippet = method.text.take(500), // 截取前500字符
                databaseOperation = dbOp
            ))
        }

        // 解析方法体中的金融操作
        method.body?.let { body ->
            parseMethodBody(body, psiClass, psiFile, operations)
        }

        return operations
    }

    /**
     * 解析方法体，识别金融操作
     */
    private fun parseMethodBody(
        body: PsiCodeBlock,
        psiClass: PsiClass,
        psiFile: PsiJavaFile,
        operations: MutableList<FinancialOperation>
    ) {
        // 查找所有方法调用
        val methodCalls = PsiTreeUtil.findChildrenOfType(body, PsiMethodCallExpression::class.java)

        methodCalls.forEach { call ->
            val callText = call.text.lowercase()
            val methodName = call.methodExpression.referenceName?.lowercase() ?: ""

            // 检查是否是金融操作方法调用
            val isFinancialCall = AMOUNT_KEYWORDS.any { callText.contains(it) } ||
                                 ACCOUNT_KEYWORDS.any { callText.contains(it) } ||
                                 INVENTORY_KEYWORDS.any { callText.contains(it) }

            if (isFinancialCall) {
                val type = when {
                    AMOUNT_KEYWORDS.any { callText.contains(it) } -> FinancialType.AMOUNT
                    ACCOUNT_KEYWORDS.any { callText.contains(it) } -> FinancialType.ACCOUNT
                    else -> FinancialType.INVENTORY
                }

                val lineNumber = getLineNumber(call, psiFile)

                operations.add(FinancialOperation(
                    type = type,
                    name = methodName,
                    className = psiClass.name ?: "",
                    filePath = psiFile.virtualFile?.path ?: "",
                    lineNumber = lineNumber,
                    description = "方法调用: $methodName",
                    codeSnippet = call.text
                ))
            }
        }

        // 查找 BigDecimal 操作
        val bigDecimalOps = findBigDecimalOperations(body, psiClass, psiFile)
        operations.addAll(bigDecimalOps)
    }

    /**
     * 查找 BigDecimal 相关操作
     */
    private fun findBigDecimalOperations(
        body: PsiCodeBlock,
        psiClass: PsiClass,
        psiFile: PsiJavaFile
    ): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()

        // 查找 new BigDecimal 或 BigDecimal.valueOf 调用
        val newExpressions = PsiTreeUtil.findChildrenOfType(body, PsiNewExpression::class.java)
        newExpressions.forEach { expr ->
            if (expr.text.contains("BigDecimal")) {
                val lineNumber = getLineNumber(expr, psiFile)
                operations.add(FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "BigDecimal构造",
                    className = psiClass.name ?: "",
                    filePath = psiFile.virtualFile?.path ?: "",
                    lineNumber = lineNumber,
                    description = "BigDecimal 对象创建",
                    codeSnippet = expr.text,
                    isAmountField = true
                ))
            }
        }

        return operations
    }

    /**
     * 解析事务信息
     */
    private fun parseTransactionInfo(element: PsiModifierListOwner): TransactionInfo? {
        val annotations = element.modifierList?.annotations ?: return null

        for (annotation in annotations) {
            val annotationName = annotation.qualifiedName ?: annotation.nameReferenceElement?.text ?: ""

            if (TRANSACTION_ANNOTATIONS.any { annotationName.contains(it) }) {
                return TransactionInfo(
                    isTransactional = true,
                    transactionAnnotation = annotationName,
                    propagation = extractAnnotationAttribute(annotation, "propagation"),
                    isolation = extractAnnotationAttribute(annotation, "isolation"),
                    readOnly = extractAnnotationAttribute(annotation, "readOnly")?.toBoolean() ?: false,
                    timeout = extractAnnotationAttribute(annotation, "timeout")?.toIntOrNull(),
                    rollbackFor = extractRollbackFor(annotation),
                    methodNames = if (element is PsiMethod) listOf(element.name) else emptyList()
                )
            }
        }

        return null
    }

    /**
     * 提取注解属性值
     */
    private fun extractAnnotationAttribute(annotation: PsiAnnotation, attributeName: String): String? {
        val attribute = annotation.findAttributeValue(attributeName) ?: return null
        return attribute.text.removeSurrounding("\"")
    }

    /**
     * 提取 rollbackFor 属性
     */
    private fun extractRollbackFor(annotation: PsiAnnotation): List<String> {
        val attribute = annotation.findAttributeValue("rollbackFor") ?: return emptyList()
        // 简化处理，提取类名
        return attribute.text.split(",")
            .map { it.trim().removeSurrounding("\"") }
            .filter { it.isNotEmpty() }
    }

    /**
     * 检测方法中的数据库操作
     */
    private fun detectDatabaseOperations(method: PsiMethod): List<DatabaseOperationType> {
        val operations = mutableListOf<DatabaseOperationType>()
        val annotations = method.modifierList?.annotations ?: return operations

        for (annotation in annotations) {
            val annotationName = annotation.qualifiedName ?: ""

            when {
                annotationName.contains("Select") -> operations.add(DatabaseOperationType.SELECT)
                annotationName.contains("Insert") -> operations.add(DatabaseOperationType.INSERT)
                annotationName.contains("Update") -> operations.add(DatabaseOperationType.UPDATE)
                annotationName.contains("Delete") -> operations.add(DatabaseOperationType.DELETE)
            }
        }

        // 检查方法名
        val methodName = method.name.lowercase()
        when {
            methodName.startsWith("select") || methodName.startsWith("find") || methodName.startsWith("get") ->
                operations.add(DatabaseOperationType.SELECT)
            methodName.startsWith("insert") || methodName.startsWith("save") || methodName.startsWith("add") ->
                operations.add(DatabaseOperationType.INSERT)
            methodName.startsWith("update") || methodName.startsWith("modify") ->
                operations.add(DatabaseOperationType.UPDATE)
            methodName.startsWith("delete") || methodName.startsWith("remove") ->
                operations.add(DatabaseOperationType.DELETE)
        }

        return operations.distinct()
    }

    /**
     * 检测单个方法的数据库操作类型
     */
    private fun detectMethodDatabaseOperation(method: PsiMethod): DatabaseOperationType? {
        val operations = detectDatabaseOperations(method)
        return operations.firstOrNull()
    }

    /**
     * 提取 BigDecimal 精度信息
     */
    private fun extractBigDecimalPrecision(field: PsiField): Int? {
        // 检查是否有 @Digits 注解
        val digitsAnnotation = field.modifierList?.annotations?.find {
            it.qualifiedName?.contains("Digits") == true
        }

        if (digitsAnnotation != null) {
            return extractAnnotationAttribute(digitsAnnotation, "integer")?.toIntOrNull()
        }

        return null
    }

    /**
     * 获取行号
     */
    private fun getLineNumber(element: PsiElement, psiFile: PsiFile): Int {
        return psiFile.viewProvider.document?.getLineNumber(element.textRange.startOffset)?.plus(1) ?: 1
    }

    /**
     * 解析后的 Java 文件信息
     */
    data class ParsedJavaFile(
        val filePath: String,
        val className: String,
        val financialOperations: List<FinancialOperation>,
        val transactionInfo: TransactionInfo?,
        val databaseOperations: List<DatabaseOperationType>
    )
}
