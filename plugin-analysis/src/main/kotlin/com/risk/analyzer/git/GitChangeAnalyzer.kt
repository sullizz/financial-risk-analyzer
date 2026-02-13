package com.risk.analyzer.git

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.LocalFileSystem
import com.risk.analyzer.model.ChangeType
import com.risk.analyzer.model.FileChange
import com.risk.analyzer.model.MethodChange
import git4idea.GitUtil
import git4idea.GitVcs
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler
import git4idea.repo.GitRepository
import java.io.File
import java.util.concurrent.CompletableFuture

/**
 * Git 变更分析器
 * 用于获取当前分支与基准分支的差异，提取文件级和方法级变更
 */
class GitChangeAnalyzer(private val project: Project) {

    companion object {
        private val DEFAULT_BASE_BRANCHES = listOf("main", "master", "develop")
        private val LOG = Logger.getInstance(GitChangeAnalyzer::class.java)
    }

    /**
     * 获取 Git 仓库
     */
    fun getRepository(): GitRepository? {
        val repositories = GitUtil.getRepositoryManager(project).repositories
        return repositories.firstOrNull()
    }

    /**
     * 获取所有 Git 仓库
     */
    fun getAllRepositories(): List<GitRepository> {
        return GitUtil.getRepositoryManager(project).repositories
    }

    /**
     * 获取当前分支名称
     */
    fun getCurrentBranch(): String? {
        return getRepository()?.currentBranchName
    }

    /**
     * 获取基准分支（自动检测 main/master/develop）
     */
    fun detectBaseBranch(): String? {
        val repository = getRepository() ?: return null
        val branches = repository.branches

        // 先尝试本地分支
        val localBranch = DEFAULT_BASE_BRANCHES.firstOrNull {
            branches.findLocalBranch(it) != null
        }
        if (localBranch != null) return localBranch

        // 再尝试远程分支
        return DEFAULT_BASE_BRANCHES.firstOrNull { branchName ->
            branches.remoteBranches.any { it.name == "origin/$branchName" }
        }?.let { "origin/$it" }
    }

    /**
     * 获取仓库根路径
     */
    fun getRepositoryRootPath(): String? {
        return getRepository()?.root?.path
    }

    /**
     * 获取分支间差异的文件变更列表
     * @param baseBranch 基准分支
     * @param targetBranch 目标分支（默认当前分支）
     */
    fun getFileChanges(
        baseBranch: String,
        targetBranch: String? = null
    ): CompletableFuture<List<FileChange>> {
        return CompletableFuture.supplyAsync {
            val repository = getRepository()
            if (repository == null) {
                LOG.warn("No Git repository found in project")
                return@supplyAsync emptyList<FileChange>()
            }

            val currentBranch = targetBranch ?: repository.currentBranchName ?: "HEAD"
            LOG.info("Analyzing diff between $baseBranch and $currentBranch")

            try {
                // 获取分支间的差异文件列表（使用 three-dot 获取分叉点后的差异）
                getBranchDiffFiles(repository, baseBranch, currentBranch)
            } catch (e: Exception) {
                LOG.error("Error getting branch diff: ${e.message}", e)
                emptyList()
            }
        }
    }

    /**
     * 获取两个分支之间的差异文件
     */
    private fun getBranchDiffFiles(
        repository: GitRepository,
        baseBranch: String,
        targetBranch: String
    ): List<FileChange> {
        val root = repository.root
        val rootPath = root.path
        val changes = mutableListOf<FileChange>()

        try {
            // 使用 GitLineHandler 执行 git diff 命令
            val git = Git.getInstance()

            val handler = GitLineHandler(project, root, GitCommand.DIFF)
            handler.addParameters("--name-status")
            // 使用 three-dot 获取分叉点后的所有变更
            handler.addParameters("$baseBranch...$targetBranch")

            val result = git.runCommand(handler)
            if (!result.success() || result.outputAsJoinedString.isNullOrBlank()) {
                LOG.warn("Git diff failed or no output. Success: ${result.success()}, Error: ${result.errorOutputAsJoinedString}")

                // 尝试使用 two-dot 语法
                val handler2 = GitLineHandler(project, root, GitCommand.DIFF)
                handler2.addParameters("--name-status")
                handler2.addParameters("$baseBranch..$targetBranch")

                val result2 = git.runCommand(handler2)
                if (!result2.success() || result2.outputAsJoinedString.isNullOrBlank()) {
                    LOG.warn("Git diff with two-dot also failed. Trying with origin/ prefix...")

                    // 尝试添加 origin/ 前缀
                    val remoteBase = if (!baseBranch.startsWith("origin/")) "origin/$baseBranch" else baseBranch
                    val handler3 = GitLineHandler(project, root, GitCommand.DIFF)
                    handler3.addParameters("--name-status")
                    handler3.addParameters("$remoteBase...$targetBranch")

                    val result3 = git.runCommand(handler3)
                    if (!result3.success()) {
                        LOG.error("Git diff failed with all attempts")
                        return emptyList()
                    }
                    parseDiffOutput(result3.output, rootPath, repository, remoteBase, targetBranch, changes)
                } else {
                    parseDiffOutput(result2.output, rootPath, repository, baseBranch, targetBranch, changes)
                }
            } else {
                parseDiffOutput(result.output, rootPath, repository, baseBranch, targetBranch, changes)
            }
        } catch (e: Exception) {
            LOG.error("Error in getBranchDiffFiles", e)
        }

        LOG.info("Found ${changes.size} changed files")
        return changes
    }

    /**
     * 解析 diff 输出
     */
    private fun parseDiffOutput(
        output: List<String>,
        rootPath: String,
        repository: GitRepository,
        baseBranch: String,
        targetBranch: String,
        changes: MutableList<FileChange>
    ) {
        val lines = output.filter { it.isNotBlank() }
        LOG.info("Parsing ${lines.size} diff lines")

        for (line in lines) {
            try {
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size < 2) continue

                val statusChar = parts[0][0]
                val (changeType, filePath) = when {
                    parts.size >= 3 && (statusChar == 'R' || statusChar == 'C') -> {
                        // 重命名/复制: R100 old_path new_path
                        Pair(when (statusChar) {
                            'R' -> ChangeType.RENAMED
                            'C' -> ChangeType.MODIFIED
                            else -> ChangeType.MODIFIED
                        }, parts[2])
                    }
                    else -> {
                        Pair(when (statusChar) {
                            'A' -> ChangeType.ADDED
                            'D' -> ChangeType.DELETED
                            'M' -> ChangeType.MODIFIED
                            else -> ChangeType.MODIFIED
                        }, parts[1])
                    }
                }

                // 构建绝对路径
                val absolutePath = "$rootPath/$filePath"

                // 获取文件内容
                val oldContent = getFileContentAtRef(repository, baseBranch, filePath)
                val newContent = if (changeType == ChangeType.DELETED) {
                    null
                } else {
                    File(absolutePath).takeIf { it.exists() }?.readText()
                }

                changes.add(
                    FileChange(
                        filePath = absolutePath,  // 使用绝对路径
                        changeType = changeType,
                        oldContent = oldContent,
                        newContent = newContent,
                        diffContent = getDiffContent(repository, baseBranch, targetBranch, filePath),
                        methodChanges = emptyList()
                    )
                )
            } catch (e: Exception) {
                LOG.warn("Error parsing diff line: $line", e)
            }
        }
    }

    /**
     * 获取指定分支/提交中的文件内容
     */
    private fun getFileContentAtRef(repository: GitRepository, ref: String, filePath: String): String? {
        return try {
            val root = repository.root
            val git = Git.getInstance()

            val handler = GitLineHandler(project, root, GitCommand.SHOW)
            handler.addParameters("$ref:$filePath")

            val result = git.runCommand(handler)
            if (result.success()) {
                result.outputAsJoinedString
            } else {
                null
            }
        } catch (e: Exception) {
            // 文件可能在 base 分支中不存在（新添加的文件）
            null
        }
    }

    /**
     * 获取指定文件的 diff 内容
     */
    private fun getDiffContent(
        repository: GitRepository,
        baseBranch: String,
        targetBranch: String,
        filePath: String
    ): String? {
        return try {
            val root = repository.root
            val git = Git.getInstance()

            val handler = GitLineHandler(project, root, GitCommand.DIFF)
            handler.addParameters("$baseBranch...$targetBranch")
            handler.addParameters("--", filePath)

            val result = git.runCommand(handler)
            if (result.success()) {
                result.outputAsJoinedString
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 获取未提交的变更（本地工作区变更）
     */
    fun getUncommittedChanges(): List<FileChange> {
        val repository = getRepository() ?: return emptyList()
        val rootPath = repository.root.path
        val changes = mutableListOf<FileChange>()

        try {
            val git = Git.getInstance()
            val handler = GitLineHandler(project, repository.root, GitCommand.DIFF)
            handler.addParameters("--name-status")
            handler.addParameters("HEAD")

            val result = git.runCommand(handler)
            if (!result.success() || result.output.isEmpty()) return emptyList()

            for (line in result.output.filter { it.isNotBlank() }) {
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size < 2) continue

                val statusChar = parts[0][0]
                val filePath = parts[1]

                val changeType = when (statusChar) {
                    'A' -> ChangeType.ADDED
                    'D' -> ChangeType.DELETED
                    'M' -> ChangeType.MODIFIED
                    'R' -> ChangeType.RENAMED
                    else -> ChangeType.MODIFIED
                }

                val absolutePath = "$rootPath/$filePath"
                val newContent = if (changeType == ChangeType.DELETED) {
                    null
                } else {
                    File(absolutePath).takeIf { it.exists() }?.readText()
                }

                changes.add(
                    FileChange(
                        filePath = absolutePath,
                        changeType = changeType,
                        oldContent = getFileContentAtRef(repository, "HEAD", filePath),
                        newContent = newContent,
                        methodChanges = emptyList()
                    )
                )
            }
        } catch (e: Exception) {
            LOG.error("Error getting uncommitted changes", e)
        }

        return changes
    }

    /**
     * 检查文件是否是 Java 文件
     */
    fun isJavaFile(file: VirtualFile): Boolean {
        return file.extension == "java"
    }

    /**
     * 检查文件是否是 MyBatis XML 文件
     */
    fun isMyBatisFile(file: VirtualFile): Boolean {
        return file.extension == "xml" &&
               (file.path.contains("mapper") || file.path.contains("mybatis"))
    }

    /**
     * 过滤出需要分析的文件
     */
    fun filterAnalyzableFiles(fileChanges: List<FileChange>): List<FileChange> {
        return fileChanges.filter { change ->
            change.filePath.endsWith(".java") ||
            (change.filePath.endsWith(".xml") && change.filePath.contains("mapper"))
        }
    }
}
