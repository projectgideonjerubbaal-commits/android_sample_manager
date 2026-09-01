package com.samplemanager.ui.util

data class TreeNode(
    val name: String,
    val path: String,
    val children: Map<String, TreeNode>
)

/**
 * Ports src/utils/fileTree.ts. Builds a folder tree from library sample paths,
 * rooted at the configured library folder keys (SAF uri strings).
 */
object FolderTree {
    fun build(filePaths: List<String>, rootFolders: List<String>): List<TreeNode> {
        val treeRoots = LinkedHashMap<String, TreeNode>()
        rootFolders.forEach { root ->
            val name = root.substringAfterLast('/')
            treeRoots[root] = TreeNode(name, root, emptyMap())
        }

        filePaths.forEach { filePath ->
            val root = rootFolders.firstOrNull { filePath.startsWith(it) } ?: return@forEach
            var node = treeRoots[root] ?: return@forEach
            val relative = filePath.substring(root.length).trimStart('/')
            val parts = relative.split('/').dropLast(1).filter { it.isNotEmpty() }
            var currentPath = root
            for (part in parts) {
                currentPath = "$currentPath/$part"
                val existing = node.children[part]
                if (existing == null) {
                    val child = TreeNode(part, currentPath, emptyMap())
                    val children = mutableMapOf<String, TreeNode>()
                    children.putAll(node.children)
                    children[part] = child
                    node = node.copy(children = children)
                    treeRoots[root] = updateTree(treeRoots[root]!!, node)
                } else {
                    node = existing
                }
            }
        }
        return treeRoots.values.toList()
    }

    private fun updateTree(root: TreeNode, newNode: TreeNode): TreeNode {
        if (root.path == newNode.path) return newNode
        val updatedChildren = root.children.mapValues { (_, c) -> updateTree(c, newNode) }
        return root.copy(children = updatedChildren)
    }
}
