package no.trm.mobil.player

/**
 * Husker en pause som er trykket i appen, til Lyrion har bekreftet den. Et nytt trykk på «spill» opphever den,
 * og en eldre pause kan ikke bekrefte en nyere.
 */
class UnconfirmedPause {
    private var lastToken = 0
    private var pending: Int? = null

    val isPending: Boolean
        @Synchronized get() = pending != null

    @Synchronized
    fun request(): Int {
        lastToken += 1
        pending = lastToken
        return lastToken
    }

    @Synchronized
    fun pendingToken(): Int? = pending

    @Synchronized
    fun confirm(token: Int) {
        if (pending == token) pending = null
    }

    @Synchronized
    fun clear() {
        pending = null
    }
}
