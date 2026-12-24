/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import androidx.appcompat.app.AlertDialog

internal fun showRestoreNamesDialog(
    context: Context,
    removedIds: Collection<Int>,
    onRestore: (Int) -> Unit
) {
    val names = removedIds.map { MainActivity.database.getName(it) }.sortedBy { it.name }
    val dialog = AlertDialog.Builder(context, R.style.AlertDialogTheme)
        .setTitle(R.string.restore_removed_names)
        .setNegativeButton(R.string.cancel, null)
    if (names.isEmpty()) {
        dialog.setMessage(R.string.no_removed_names)
    } else {
        dialog.setItems(names.map { it.name }.toTypedArray()) { _, index ->
            onRestore(names[index].id)
        }
    }
    dialog.show()
}
