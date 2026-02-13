package com.risk.analyzer.rules.checker

import com.risk.analyzer.model.*

/**
 * 核对建议生成器实现
 */
class CheckSuggestionGeneratorImpl {

    /**
     * 根据风险项和金融操作生成核对建议
     */
    fun generate(risks: List<RiskItem>, operations: List<FinancialOperation>): List<CheckSuggestion> {
        val suggestions = mutableListOf<CheckSuggestion>()

        // 根据风险规则 ID 生成建议
        risks.forEach { risk ->
            when (risk.ruleId) {
                "FINANCIAL-001" -> suggestions.addAll(generateTransactionSuggestions(risk))
                "FINANCIAL-002" -> suggestions.addAll(generatePrecisionSuggestions(risk))
                "DATABASE-001" -> suggestions.addAll(generateFullTableUpdateSuggestions(risk))
                "INVENTORY-001" -> suggestions.addAll(generateInventorySuggestions(risk))
                "VALIDATION-001" -> suggestions.addAll(generateValidationSuggestions(risk))
                "CONCURRENT-001" -> suggestions.addAll(generateConcurrentSuggestions(risk))
                "NULL-001" -> suggestions.addAll(generateNullCheckSuggestions(risk))
                "EXCEPTION-001" -> suggestions.addAll(generateExceptionHandlingSuggestions(risk))
            }
        }

        // 根据操作类型生成通用建议
        val hasAmount = operations.any { it.type == FinancialType.AMOUNT }
        val hasAccount = operations.any { it.type == FinancialType.ACCOUNT }
        val hasInventory = operations.any { it.type == FinancialType.INVENTORY }

        if (hasAmount) {
            suggestions.addAll(generateAmountCheckSuggestions())
        }
        if (hasAccount) {
            suggestions.addAll(generateAccountCheckSuggestions())
        }
        if (hasInventory) {
            suggestions.addAll(generateInventoryCheckSuggestions())
        }

        return suggestions.distinctBy { it.title }
    }

    private fun generateTransactionSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.INTERNAL,
                title = "事务一致性核对",
                description = "验证金额更新操作的原子性和一致性",
                implementation = """
                    1. 在方法上添加 @Transactional 注解
                    2. 配置合适的传播行为和隔离级别
                    3. 确保异常时正确回滚
                """.trimIndent(),
                codeExample = """
                    @Transactional(rollbackFor = Exception.class)
                    public void updateAmount(Long accountId, BigDecimal amount) {
                        // 业务逻辑
                    }
                """.trimIndent(),
                checkpoints = listOf(
                    "验证事务是否正确配置",
                    "测试异常情况下的回滚",
                    "检查并发场景下的事务隔离",
                    "确认传播行为是否符合预期"
                ),
                relatedRiskIds = listOf(risk.id)
            ),
            CheckSuggestion(
                category = CheckCategory.CONSISTENCY,
                title = "分布式事务核对",
                description = "跨服务场景下的事务一致性",
                implementation = "使用 Seata/TCC/本地消息表等分布式事务方案",
                checkpoints = listOf(
                    "确认是否涉及跨服务调用",
                    "验证分布式事务方案",
                    "检查补偿机制"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generatePrecisionSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.CORRECTNESS,
                title = "金额精度核对",
                description = "验证金额计算的精度和舍入规则",
                implementation = """
                    1. 使用 String 构造函数创建 BigDecimal
                    2. 明确指定精度和舍入模式
                    3. 统一金额精度规范（如：2位小数）
                """.trimIndent(),
                codeExample = """
                    // 正确方式
                    BigDecimal amount = new BigDecimal("100.00");
                    amount = amount.setScale(2, RoundingMode.HALF_UP);

                    // 错误方式
                    BigDecimal wrong = new BigDecimal(0.1); // 精度丢失
                """.trimIndent(),
                checkpoints = listOf(
                    "验证金额字段精度",
                    "检查舍入模式是否统一",
                    "确认数据库字段精度匹配"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateFullTableUpdateSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.CORRECTNESS,
                title = "全表操作防护",
                description = "防止误操作全表更新/删除",
                implementation = """
                    1. 添加 WHERE 条件限制
                    2. 使用 LIMIT 子句限制影响行数
                    3. 关键操作需要 DBA 审批
                """.trimIndent(),
                sqlTemplate = """
                    -- 安全的更新方式
                    UPDATE account
                    SET balance = balance - #{amount}
                    WHERE id = #{accountId}
                    AND balance >= #{amount}
                    LIMIT 1;

                    -- 添加版本号实现乐观锁
                    UPDATE account
                    SET balance = balance - #{amount}, version = version + 1
                    WHERE id = #{accountId}
                    AND version = #{version};
                """.trimIndent(),
                checkpoints = listOf(
                    "验证 WHERE 条件是否完整",
                    "检查是否有 LIMIT 限制",
                    "确认是否需要 DBA 审批",
                    "验证操作影响范围"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateInventorySuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.BYPASS,
                title = "库存旁路核对",
                description = "建立独立的库存核对通道",
                implementation = """
                    1. 定期与库存中心对账
                    2. 建立库存快照机制
                    3. 实现库存预警和异常告警
                """.trimIndent(),
                checkpoints = listOf(
                    "验证库存扣减准确性",
                    "检查超卖风险",
                    "核对库存快照",
                    "确认库存回滚机制"
                ),
                relatedRiskIds = listOf(risk.id)
            ),
            CheckSuggestion(
                category = CheckCategory.INTERNAL,
                title = "库存扣减校验",
                description = "确保库存扣减操作的原子性和正确性",
                implementation = "使用数据库条件更新实现原子扣减",
                codeExample = """
                    // 使用数据库条件更新防止超卖
                    @Update("UPDATE inventory SET stock = stock - #{qty} " +
                            "WHERE sku_id = #{skuId} AND stock >= #{qty}")
                    int deductStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);

                    // 检查返回值
                    if (affectedRows == 0) {
                        throw new InsufficientStockException("库存不足");
                    }
                """.trimIndent(),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateValidationSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.UPSTREAM,
                title = "上游数据验证",
                description = "验证上游系统传递的数据",
                implementation = """
                    1. 非空检查
                    2. 范围检查
                    3. 格式检查
                    4. 业务规则验证
                """.trimIndent(),
                codeExample = """
                    public void processPayment(PaymentRequest request) {
                        // 非空检查
                        Objects.requireNonNull(request, "支付请求不能为空");
                        Objects.requireNonNull(request.getAmount(), "金额不能为空");

                        // 范围检查
                        if (request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                            throw new IllegalArgumentException("金额必须大于0");
                        }

                        // 精度检查
                        if (request.getAmount().scale() > 2) {
                            throw new IllegalArgumentException("金额精度不能超过2位小数");
                        }
                    }
                """.trimIndent(),
                checkpoints = listOf(
                    "验证必填字段非空",
                    "检查数值范围",
                    "验证格式正确性",
                    "确认业务规则"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateConcurrentSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.CONSISTENCY,
                title = "并发控制核对",
                description = "验证并发场景下的数据一致性",
                implementation = """
                    1. 数据库事务隔离
                    2. 乐观锁（版本号）
                    3. 分布式锁
                """.trimIndent(),
                codeExample = """
                    // 乐观锁示例
                    @Update("UPDATE account SET balance = #{balance}, version = version + 1 " +
                            "WHERE id = #{id} AND version = #{version}")
                    int updateWithVersion(Account account);

                    // 分布式锁示例
                    @RedisLock(key = "'account:' + #accountId", waitTime = 3000)
                    public void updateAccount(Long accountId, BigDecimal amount) {
                        // 业务逻辑
                    }
                """.trimIndent(),
                checkpoints = listOf(
                    "验证锁机制正确性",
                    "检查死锁风险",
                    "确认锁超时处理",
                    "测试高并发场景"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateNullCheckSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.CORRECTNESS,
                title = "空值检查核对",
                description = "确保关键数据的空值安全",
                implementation = "添加空值检查和默认值处理",
                codeExample = """
                    // 使用 Optional
                    Optional.ofNullable(upstreamData)
                        .map(Data::getAmount)
                        .orElse(BigDecimal.ZERO);

                    // 使用工具类
                    Objects.requireNonNull(data, "数据不能为空");

                    // 使用注解
                    public void process(@NotNull String orderId, @NotBlank String userId) {
                        // ...
                    }
                """.trimIndent(),
                checkpoints = listOf(
                    "验证关键字段非空",
                    "检查上游返回值",
                    "确认默认值处理"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateExceptionHandlingSuggestions(risk: RiskItem): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.INTERNAL,
                title = "异常处理核对",
                description = "确保关键操作的异常处理完整",
                implementation = "添加 try-catch 块和补偿机制",
                codeExample = """
                    try {
                        // 执行关键操作
                        accountService.deduct(accountId, amount);
                    } catch (InsufficientBalanceException e) {
                        // 业务异常处理
                        log.warn("余额不足: accountId={}", accountId);
                        throw e;
                    } catch (Exception e) {
                        // 系统异常处理
                        log.error("扣款失败: accountId={}", accountId, e);
                        // 补偿或重试
                        compensate(accountId, amount);
                        throw new PaymentException("支付失败", e);
                    }
                """.trimIndent(),
                checkpoints = listOf(
                    "验证异常捕获完整",
                    "检查异常处理逻辑",
                    "确认补偿机制",
                    "验证日志记录"
                ),
                relatedRiskIds = listOf(risk.id)
            )
        )
    }

    private fun generateAmountCheckSuggestions(): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.UPSTREAM_DOWNSTREAM,
                title = "金额上下游核对",
                description = "验证金额在系统间传递的一致性",
                implementation = "建立金额签名和校验机制",
                sqlTemplate = """
                    -- 核对上下游金额总和
                    SELECT
                        upstream.total_amount AS upstream_total,
                        internal.total_amount AS internal_total,
                        upstream.total_amount - internal.total_amount AS diff
                    FROM (
                        SELECT SUM(amount) AS total_amount FROM upstream_orders
                        WHERE date = #{date}
                    ) upstream,
                    (
                        SELECT SUM(amount) AS total_amount FROM internal_orders
                        WHERE date = #{date}
                    ) internal
                    HAVING ABS(diff) > 0.01;
                """.trimIndent(),
                checkpoints = listOf(
                    "核对金额总和",
                    "验证计算公式",
                    "检查精度一致性"
                )
            )
        )
    }

    private fun generateAccountCheckSuggestions(): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.UPSTREAM_DOWNSTREAM,
                title = "账户数据核对",
                description = "验证账户数据的完整性",
                implementation = "定期对账和签名校验",
                checkpoints = listOf(
                    "验证账户 ID 格式",
                    "检查账户状态",
                    "核对账户余额"
                )
            )
        )
    }

    private fun generateInventoryCheckSuggestions(): List<CheckSuggestion> {
        return listOf(
            CheckSuggestion(
                category = CheckCategory.CONSISTENCY,
                title = "库存一致性核对",
                description = "验证库存数据的准确性",
                implementation = "建立库存快照和对账机制",
                checkpoints = listOf(
                    "核对库存数量",
                    "验证库存变动记录",
                    "检查库存预警"
                )
            )
        )
    }
}
