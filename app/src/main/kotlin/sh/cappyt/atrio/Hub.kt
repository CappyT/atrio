package sh.cappyt.atrio

import java.time.LocalDateTime

class Hub(val pages: PageStack, var clock: () -> LocalDateTime)
