package es.dam.psp.ut2.practicas

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.time.measureTime

/**
 * Práctica 2 · Banco concurrente.
 *
 * Apuntes UT-2, apartados 5 (condición de carrera), 6.1 (synchronized y ReentrantLock) y
 * 6.2 (interbloqueo y volcado de hilos).
 * Ejecutar: ▶ junto a `main`. La versión se elige con un argumento del programa
 * (Run > Edit Configurations > Program arguments): sinproteger (por defecto), anidado,
 * ordenado o trylock. Muestra el total inicial, el final y el tiempo.
 *
 * 10 cuentas con 1000 € cada una. 8 hilos hacen transferencias aleatorias entre ellas.
 * El dinero total (10 000 €) debe mantenerse siempre: las transferencias solo lo mueven.
 */

class Cuenta(val id: Int, var saldo: Long) {
    val lock = ReentrantLock()
}

class Banco(nCuentas: Int, saldoInicial: Long) {
    val cuentas = List(nCuentas) { Cuenta(it, saldoInicial) }

    /** a) Mueve [cantidad] de [origen] a [destino] si hay saldo suficiente. SIN PROTEGER. */
    fun transferir(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        if (origen.saldo >= cantidad) {
            origen.saldo -= cantidad
            destino.saldo += cantidad
        }
    }

    /** b) Bloquea el origen y dentro el destino. Puede producir interbloqueo. */
    fun transferirAnidado(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        synchronized(origen) {
            synchronized(destino) {
                transferir(origen, destino, cantidad)
            }
        }
    }

    /** c) Bloquea siempre primero la cuenta de menor id. */
    fun transferirOrdenado(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        val primera = if (origen.id < destino.id) origen else destino
        val segunda = if (origen.id < destino.id) destino else origen
        synchronized(primera) {
            synchronized(segunda) {
                transferir(origen, destino, cantidad)
            }
        }
    }

    /** d) lock() del origen y tryLock() del destino; si no lo consigue, suelta el origen y reintenta. */
    fun transferirTryLock(origen: Cuenta, destino: Cuenta, cantidad: Long) {
        while (true) {
            origen.lock.lock()
            try {
                if (destino.lock.tryLock()) {
                    try {
                        transferir(origen, destino, cantidad)
                        return
                    } finally {
                        destino.lock.unlock()
                    }
                }
            } finally {
                origen.lock.unlock()
            }
        }
    }

    fun total(): Long = cuentas.sumOf { it.saldo }
}

const val HILOS_BANCO = 8
const val OPERACIONES = 200_000

fun main(args: Array<String>) {
    val version = args.firstOrNull() ?: "sinproteger"
    val banco = Banco(10, 1000)
    val operacion: (Cuenta, Cuenta, Long) -> Unit = when (version) {
        "sinproteger" -> banco::transferir
        "anidado" -> banco::transferirAnidado
        "ordenado" -> banco::transferirOrdenado
        "trylock" -> banco::transferirTryLock
        else -> {
            println("Versión desconocida: $version (sinproteger, anidado, ordenado o trylock)")
            return
        }
    }
    println("Versión: $version")
    println("Total inicial: ${banco.total()} €")

    val tiempo = measureTime {
        List(HILOS_BANCO) {
            thread {
                repeat(OPERACIONES) {
                    val o = banco.cuentas.random()
                    var d = banco.cuentas.random()
                    while (d === o) d = banco.cuentas.random()   // origen y destino distintos
                    operacion(o, d, Random.nextLong(1, 50))
                }
            }
        }.forEach { it.join() }
    }

    println("Total final:   ${banco.total()} €   (tiempo: $tiempo)")
}
