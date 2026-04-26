package org.nullist.finbox.domain.model

import org.nullist.finbox.domain.event.DomainEvent

sealed class CommandResult {
    data class Success(
        val directory: WatchedDirectory,
        val events: List<DomainEvent>
    ) : CommandResult()

    data class Failure(
        val error: DomainError
    ) : CommandResult()
}

fun CommandResult.then(action: (WatchedDirectory) -> CommandResult): CommandResult =
    when (this) {
        is CommandResult.Success -> when (val next = action(directory)) {
            is CommandResult.Success -> CommandResult.Success(
                directory = next.directory,
                events = this.events + next.events
            )
            is CommandResult.Failure -> next
        }
        is CommandResult.Failure -> this
    }
