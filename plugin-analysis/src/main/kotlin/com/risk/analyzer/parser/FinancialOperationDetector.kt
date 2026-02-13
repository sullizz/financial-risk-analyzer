package com.risk.analyzer.parser

import com.intellij.openapi.project.Project
import com.intellij.psi.*
import com.risk.analyzer.model.*

/**
 * 金融操作检测器
 * 识别代码中的金融操作（金额、账户、库存等）
 */
class FinancialOperationDetector(private val project: Project) {

    companion object {
        // 金额相关关键词（扩展）
        private val AMOUNT_PATTERNS = mapOf(
            "amount" to "金额",
            "balance" to "余额",
            "price" to "价格",
            "fee" to "费用",
            "cost" to "成本",
            "payment" to "支付",
            "refund" to "退款",
            "transfer" to "转账",
            "deposit" to "存款",
            "withdraw" to "取款",
            "credit" to "信用",
            "debit" to "借记",
            "capital" to "资金",
            "profit" to "利润",
            "loss" to "亏损",
            "interest" to "利息",
            "tax" to "税费",
            "discount" to "折扣",
            "coupon" to "优惠券"
        )

        // 账户相关关键词
        private val ACCOUNT_PATTERNS = mapOf(
            "account" to "账户",
            "accountId" to "账户ID",
            "accountNo" to "账户编号",
            "accountNumber" to "账号",
            "userId" to "用户ID",
            "customerId" to "客户ID",
            "merchantId" to "商户ID"
        )

        // 库存相关关键词
        private val INVENTORY_PATTERNS = mapOf(
            "stock" to "库存",
            "inventory" to "存货",
            "quantity" to "数量",
            "qty" to "数量",
            "sku" to "SKU",
            "skuId" to "SKU ID",
            "productId" to "商品ID",
            "itemCount" to "项目数量"
        )

        // 危险操作关键词
        private val DANGEROUS_OPERATIONS = listOf(
            "deduct", "subtract", "reduce", "decrease",  // 扣减
            "add", "increase", "plus", "increment",      // 增加
            "freeze", "unfreeze", "lock", "unlock",      // 冻结/锁定
            "transfer", "move", "shift"                  // 转移
        )
    }

    /**
     * 检测 PsiElement 中的金融操作
     */
    fun detect(element: PsiElement): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()

        when (element) {
            is PsiJavaFile -> operations.addAll(detectInFile(element))
            is PsiClass -> operations.addAll(detectInClass(element))
            is PsiMethod -> operations.addAll(detectInMethod(element))
            is PsiField -> detectInField(element)?.let { operations.add(it) }
            is PsiMethodCallExpression -> detectInMethodCall(element)?.let { operations.add(it) }
        }

        return operations
    }

    /**
     * 在文件中检测金融操作
     */
    private fun detectInFile(file: PsiJavaFile): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()
        file.classes.forEach { psiClass ->
            operations.addAll(detectInClass(psiClass))
        }
        return operations
    }

    /**
     * 在类中检测金融操作
     */
    private fun detectInClass(psiClass: PsiClass): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()
        val className = psiClass.name ?: ""
        val filePath = psiClass.containingFile?.virtualFile?.path ?: ""

        // 检查类名是否包含金融关键词
        val classType = detectFinancialType(className)
        if (classType != null) {
            operations.add(FinancialOperation(
                type = classType,
                name = className,
                className = className,
                filePath = filePath,
                lineNumber = 1,
                description = "金融相关类: $className",
                codeSnippet = psiClass.text.take(200)
            ))
        }

        // 检查字段
        psiClass.fields.forEach { field ->
            detectInField(field)?.let { operations.add(it) }
        }

        // 检查方法
        psiClass.methods.forEach { method ->
            operations.addAll(detectInMethod(method))
        }

        return operations
    }

    /**
     * 在方法中检测金融操作
     */
    private fun detectInMethod(method: PsiMethod): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()
        val methodName = method.name
        val className = (method.parent as? PsiClass)?.name ?: ""
        val filePath = method.containingFile?.virtualFile?.path ?: ""
        val lineNumber = getLineNumber(method)

        // 检查方法名是否包含金融关键词
        val methodType = detectFinancialType(methodName)
        if (methodType != null) {
            val isDangerous = DANGEROUS_OPERATIONS.any { methodName.lowercase().contains(it) }

            operations.add(FinancialOperation(
                type = methodType,
                name = methodName,
                className = className,
                filePath = filePath,
                lineNumber = lineNumber,
                description = buildMethodDescription(methodName, methodType, isDangerous),
                codeSnippet = method.text.take(300),
                databaseOperation = detectDatabaseOperation(method)
            ))
        }

        // 检查方法体中的操作
        method.body?.let { body ->
            operations.addAll(detectInCodeBlock(body, className, filePath))
        }

        return operations
    }

    /**
     * 在代码块中检测金融操作
     */
    private fun detectInCodeBlock(block: PsiCodeBlock, className: String, filePath: String): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()

        // 查找方法调用
        block.accept(object : JavaRecursiveElementVisitor() {
            override fun visitMethodCallExpression(expression: PsiMethodCallExpression) {
                super.visitMethodCallExpression(expression)
                detectInMethodCall(expression)?.let { operations.add(it) }
            }
        })

        return operations
    }

    /**
     * 在方法调用中检测金融操作
     */
    private fun detectInMethodCall(call: PsiMethodCallExpression): FinancialOperation? {
        val callText = call.text
        val methodName = call.methodExpression.referenceName ?: return null
        val className = (call.methodExpression.qualifier as? PsiReferenceExpression)?.qualifiedName ?: ""

        val type = detectFinancialType(callText) ?: return null
        val lineNumber = getLineNumber(call)

        return FinancialOperation(
            type = type,
            name = methodName,
            className = className,
            filePath = call.containingFile?.virtualFile?.path ?: "",
            lineNumber = lineNumber,
            description = "方法调用: $methodName",
            codeSnippet = callText.take(200)
        )
    }

    /**
     * 在字段中检测金融操作
     */
    private fun detectInField(field: PsiField): FinancialOperation? {
        val fieldName = field.name
        val fieldType = field.type.presentableText
        val className = (field.parent as? PsiClass)?.name ?: ""
        val filePath = field.containingFile?.virtualFile?.path ?: ""
        val lineNumber = getLineNumber(field)

        val type = detectFinancialType(fieldName) ?: return null

        // 检查是否是 BigDecimal 类型
        val isAmountField = fieldType.contains("BigDecimal") || type == FinancialType.AMOUNT

        return FinancialOperation(
            type = type,
            name = fieldName,
            className = className,
            filePath = filePath,
            lineNumber = lineNumber,
            description = "字段: $fieldName ($fieldType)",
            codeSnippet = field.text,
            isAmountField = isAmountField
        )
    }

    /**
     * 检测金融类型
     */
    private fun detectFinancialType(text: String): FinancialType? {
        val textLower = text.lowercase()

        // 检查金额
        AMOUNT_PATTERNS.keys.forEach { pattern ->
            if (textLower.contains(pattern.lowercase())) {
                return FinancialType.AMOUNT
            }
        }

        // 检查账户
        ACCOUNT_PATTERNS.keys.forEach { pattern ->
            if (textLower.contains(pattern.lowercase())) {
                return FinancialType.ACCOUNT
            }
        }

        // 检查库存
        INVENTORY_PATTERNS.keys.forEach { pattern ->
            if (textLower.contains(pattern.lowercase())) {
                return FinancialType.INVENTORY
            }
        }

        return null
    }

    /**
     * 检测数据库操作类型
     */
    private fun detectDatabaseOperation(method: PsiMethod): DatabaseOperationType? {
        val methodName = method.name.lowercase()

        return when {
            methodName.startsWith("select") || methodName.startsWith("find") ||
            methodName.startsWith("get") || methodName.startsWith("query") -> DatabaseOperationType.SELECT

            methodName.startsWith("insert") || methodName.startsWith("save") ||
            methodName.startsWith("add") || methodName.startsWith("create") -> DatabaseOperationType.INSERT

            methodName.startsWith("update") || methodName.startsWith("modify") ||
            methodName.startsWith("change") || methodName.startsWith("set") -> DatabaseOperationType.UPDATE

            methodName.startsWith("delete") || methodName.startsWith("remove") -> DatabaseOperationType.DELETE

            else -> null
        }
    }

    /**
     * 构建方法描述
     */
    private fun buildMethodDescription(methodName: String, type: FinancialType, isDangerous: Boolean): String {
        val typeDesc = when (type) {
            FinancialType.AMOUNT -> "金额"
            FinancialType.ACCOUNT -> "账户"
            FinancialType.INVENTORY -> "库存"
            FinancialType.RESOURCE -> "资源"
        }

        val dangerPrefix = if (isDangerous) "⚠️ 危险操作: " else ""

        return "$dangerPrefix${typeDesc}操作方法: $methodName"
    }

    /**
     * 获取行号
     */
    private fun getLineNumber(element: PsiElement): Int {
        return element.containingFile?.viewProvider?.document
            ?.getLineNumber(element.textRange.startOffset)?.plus(1) ?: 1
    }

    /**
     * 获取所有金融关键词模式
     */
    fun getAllPatterns(): Map<String, String> {
        return AMOUNT_PATTERNS + ACCOUNT_PATTERNS + INVENTORY_PATTERNS
    }

    /**
     * 检查操作是否危险
     */
    fun isDangerousOperation(name: String): Boolean {
        val nameLower = name.lowercase()
        return DANGEROUS_OPERATIONS.any { nameLower.contains(it) }
    }
}
