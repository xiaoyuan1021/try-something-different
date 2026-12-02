package com.trysomethingdifferent.app

import com.trysomethingdifferent.app.data.SkipReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal enum class FeedOperation { SELECT, OPEN, ACCEPT, REJECT, BACK }

internal data class FeedWork(
    val operation: FeedOperation,
    val sessionId: String,
    val itemId: String? = null,
    val reason: SkipReason? = null,
)

/** UI callbacks and the draining coroutine both run on the main thread. */
internal class RecommendationActionQueue(
    private val scope: CoroutineScope,
    private val onFailure: (Exception) -> Unit,
) {
    private class Action(val feed: FeedWork?, val run: suspend () -> Unit)

    private val pending = ArrayDeque<Action>()
    private var draining = false
    private var activeFeed: FeedWork? = null

    fun submit(feed: FeedWork? = null, operation: suspend () -> Unit) {
        if (feed?.operation == FeedOperation.SELECT) {
            val tail = pending.lastOrNull()?.feed
            if (tail?.operation == FeedOperation.SELECT && tail.sessionId == feed.sessionId) pending.removeLast()
            if (pending.isEmpty() && activeFeed == feed) return
        } else if (feed != null && (activeFeed == feed || pending.any { it.feed == feed })) {
            return
        }
        pending.addLast(Action(feed, operation))
        if (draining) return
        draining = true
        scope.launch {
            try {
                while (pending.isNotEmpty()) {
                    val action = pending.removeFirst()
                    activeFeed = action.feed
                    action.run()
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                onFailure(failure)
            } finally {
                pending.clear()
                activeFeed = null
                draining = false
            }
        }
    }

    fun screenChanged(destination: AppScreen) {
        val feed = activeFeed
        // Back pressed while the chosen card is opening must return from that detail once.
        val followUpBack = if (destination == AppScreen.DETAIL && feed != null &&
            (feed.operation == FeedOperation.OPEN || feed.operation == FeedOperation.ACCEPT)
        ) {
            pending.firstOrNull { it.feed?.operation == FeedOperation.BACK && it.feed.sessionId == feed.sessionId }
        } else null
        pending.clear()
        if (followUpBack != null) pending.addLast(followUpBack)
    }
}
