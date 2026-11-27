package com.souki.game.adventure.events

import com.souki.game.adventure.dialogs.GameDialog

/**
 * Created by vincent on 12/01/2017.
 */

interface IDialogListener {

    // The parameter stays nullable: EventDispatcher is fed by DialogsManager.getDialog(), which
    // returns null for an unknown id, and callers such as MyGame and QuestManager pass that result
    // straight through. DialogTable already guards against a null dialog.
    fun onStartDialog(aDialog: GameDialog?)
    fun onStopDialog(aDialog: GameDialog?)
}
