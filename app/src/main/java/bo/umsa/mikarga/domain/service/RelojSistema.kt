package bo.umsa.mikarga.domain.service

import javax.inject.Inject
import javax.inject.Singleton

/** Reloj del sistema, unico origen de tiempo para medir recalculos. */
@Singleton
class RelojSistema
    @Inject
    constructor() : Reloj {
        override fun ahoraMillis(): Long = System.currentTimeMillis()
    }
