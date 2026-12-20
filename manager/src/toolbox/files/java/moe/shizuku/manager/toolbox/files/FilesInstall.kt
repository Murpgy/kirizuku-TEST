package moe.shizuku.manager.toolbox.files

/** One item in a Files selection, enough to decide whether Install is offered. */
data class FilesPick(val name: String, val directory: Boolean)

/** Install is offered only when every selected item is a package file. */
fun offersInstall(selected: List<FilesPick>): Boolean =
    selected.isNotEmpty() && selected.all { !it.directory && kindOf(it.name, false) == FileKind.PACKAGE }
