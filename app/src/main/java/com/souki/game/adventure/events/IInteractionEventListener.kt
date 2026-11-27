package com.souki.game.adventure.events

import com.souki.game.adventure.interactions.InteractionEvent

/**
 * Created by vincent on 16/02/2017.
 */

interface IInteractionEventListener {

    // Interaction.onInteractionEvent() explicitly tests `aEvent != null`, so the parameter has to
    // stay nullable for that check to keep making sense.
    fun onInteractionEvent(aEvent: InteractionEvent?)
}
