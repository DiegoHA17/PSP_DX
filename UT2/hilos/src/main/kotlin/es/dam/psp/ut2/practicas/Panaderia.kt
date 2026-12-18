package es.dam.psp.ut2.practicas

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.time.measureTime

/**
 * Práctica 3 · La panadería (productor-consumidor).
 *
 * Apuntes UT-2, apartados 7.1 (wait / notifyAll) y 7.2 (colas bloqueantes y píldora venenosa).
 * Ejecutar: ▶ junto a `main`. Hace la simulación dos veces, una con cada Mostrador; al final,
 * entre los tres clientes deben sumar 24 barras en cada una. El número de huecos del mostrador
 * se puede cambiar con un argumento del programa (por defecto, 5).
 *
 * 2 hornos (productores) hacen 12 barras cada uno y las dejan en un mostrador de 5 huecos.
 * 3 clientes (consumidores) compran barras hasta que se agotan las 24.
 */

data class Barra(val horno: String, val numero: Int)

interface Mostrador {
    /** Deja una barra; si el mostrador está lleno, espera. */
    fun poner(barra: Barra)
    /** Coge una barra; si está vacío, espera. */
    fun sacar(): Barra
}

/** Implementación con synchronized + wait() / notifyAll() sobre una ArrayDeque. */
class MostradorMonitor(private val capacidad: Int) : Mostrador {
    private val barras = ArrayDeque<Barra>()
    private val monitor = Object()

    override fun poner(barra: Barra) = synchronized(monitor) {
        while (barras.size == capacidad) monitor.wait()
        barras.addLast(barra)
        monitor.notifyAll()
    }

    override fun sacar(): Barra = synchronized(monitor) {
        while (barras.isEmpty()) monitor.wait()
        val barra = barras.removeFirst()
        monitor.notifyAll()
        barra
    }
}

/** La misma clase usando una ArrayBlockingQueue (sin synchronized ni wait). */
class MostradorCola(capacidad: Int) : Mostrador {
    private val cola = ArrayBlockingQueue<Barra>(capacidad)

    override fun poner(barra: Barra) = cola.put(barra)

    override fun sacar(): Barra = cola.take()
}

const val BARRAS_POR_HORNO = 12
const val HORNOS = 2
const val CLIENTES = 3

/** Barra especial que avisa a un cliente de que no quedan más (técnica de la "píldora venenosa"). */
val CERRADO = Barra("-", -1)

fun simular(mostrador: Mostrador) {
    val total = AtomicInteger()
    val hornos = List(HORNOS) { h ->
        thread(name = "horno-$h") {
            for (n in 1..BARRAS_POR_HORNO) {
                Thread.sleep(40)
                mostrador.poner(Barra("horno-$h", n))
            }
        }
    }
    val clientes = List(CLIENTES) { c ->
        thread(name = "cliente-$c") {
            var compradas = 0
            while (mostrador.sacar() != CERRADO) {
                compradas++
                Thread.sleep(100)
            }
            total.addAndGet(compradas)
            println("cliente-$c ha comprado $compradas barras")
        }
    }
    hornos.forEach { it.join() }
    repeat(CLIENTES) { mostrador.poner(CERRADO) }
    clientes.forEach { it.join() }
    println("Total: ${total.get()} barras")
}

fun main(args: Array<String>) {
    val huecos = args.firstOrNull()?.toIntOrNull() ?: 5
    if (huecos < 1) { println("El mostrador necesita al menos 1 hueco"); return }
    println("Mostrador de $huecos huecos")
    println("== Con monitor (wait / notifyAll) ==")
    println("Tiempo: ${measureTime { simular(MostradorMonitor(huecos)) }}")
    println("== Con ArrayBlockingQueue ==")
    println("Tiempo: ${measureTime { simular(MostradorCola(huecos)) }}")
}
