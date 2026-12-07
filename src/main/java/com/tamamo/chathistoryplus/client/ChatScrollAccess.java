package com.tamamo.chathistoryplus.client;

/**
 * Implemented on {@code ChatComponent} by {@code ChatComponentScrollMixin}.
 *
 * <p>The vanilla scrollbar is drawn but cannot be grabbed: {@code ChatScreen} only forwards clicks to
 * {@code handleChatQueueClicked} (the "click to release a delayed message" strip) and then to the input
 * box, so nothing ever maps a click on the scrollbar to a scroll position. This interface exposes the
 * few numbers the drag needs and the operations it performs.</p>
 */
public interface ChatScrollAccess
{
	/** Scroll to an absolute line offset, clamped to {@code [0, lines - linesPerPage]}. */
	void chathistoryplus$scrollTo(int pos);

	/** Move by a relative amount, same semantics as {@code ChatComponent.scrollChat}. */
	void chathistoryplus$scrollBy(int amount);

	/**
	 * Hit test for the draggable track.
	 *
	 * @param rawX raw screen x as passed to {@code mouseClicked}
	 * @param rawY raw screen y
	 * @return true when the click landed on the scrollbar column
	 */
	boolean chathistoryplus$isOverScrollbar(double rawX, double rawY);

	/** True while the user is holding the scrollbar. */
	boolean chathistoryplus$isDragging();

	void chathistoryplus$setDragging(boolean dragging);

	/**
	 * Move the thumb so that its centre follows the given raw screen y.
	 *
	 * @param rawY raw screen y
	 */
	void chathistoryplus$dragTo(double rawY);
}
