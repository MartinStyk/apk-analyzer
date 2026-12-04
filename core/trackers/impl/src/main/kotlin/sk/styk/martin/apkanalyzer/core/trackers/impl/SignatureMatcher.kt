package sk.styk.martin.apkanalyzer.core.trackers.impl

internal class SignatureMatcher(signatures: Collection<String>) {

    private val root = Node()

    init {
        signatures.filter(String::isNotEmpty).forEach(::add)
        linkFallbacks()
    }

    fun collectMatches(text: String, matches: MutableSet<String>) {
        var node = root
        text.forEach { char ->
            node = advance(node, char)
            matches += node.matches
        }
    }

    private fun add(signature: String) {
        val node = signature.fold(root) { parent, char -> parent.children.getOrPut(char) { Node() } }
        node.matches = node.matches + signature
    }

    private fun linkFallbacks() {
        val queue = ArrayDeque<Node>()
        root.children.values.forEach { child ->
            child.fallback = root
            queue += child
        }
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            node.children.forEach { (char, child) ->
                child.fallback = advance(node.fallback, char)
                child.matches = child.matches + child.fallback.matches
                queue += child
            }
        }
    }

    private fun advance(from: Node, char: Char): Node {
        var node = from
        while (true) {
            node.children[char]?.let { return it }
            if (node === root) return root
            node = node.fallback
        }
    }

    private class Node {
        val children = HashMap<Char, Node>()
        lateinit var fallback: Node
        var matches: List<String> = emptyList()
    }
}
