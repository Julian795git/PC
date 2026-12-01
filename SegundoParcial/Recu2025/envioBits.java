package SegundoParcial.Recu2025;

import java.util.concurrent.Semaphore;
import java.util.Random;

class Bus {
    private static final int MAX_BITS = 64;
    private final Semaphore mutex = new Semaphore(1);
    private final Semaphore[] puedeCargar = {new Semaphore(0), new Semaphore(0)}; //arr[0] = bits PC A, arr[1] = bits PC B

    private int[] esperando = {0, 0};
    private int cantSubidos = 0;
    private int cantViajando = 0;
    private int turnoActual = -1;

    public void subir (int origen) throws InterruptedException {
        boolean puedePasar = false;
        mutex.acquire();

        if (this.turnoActual == -1) {
            this.turnoActual = origen;
        }

        if (this.turnoActual == origen && cantSubidos < MAX_BITS) {
            this.cantSubidos++;
            this.cantViajando++;
            puedePasar = true;
        } else {
            esperando[origen]++;
        }
        mutex.release();

        if (!puedePasar) {
            puedeCargar[origen].acquire();
        }
    }

    public void viajar() {
        System.out.println(Thread.currentThread().getName() + " viajando");
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void bajar(int origen) throws InterruptedException {
        mutex.acquire();
        cantViajando--;

        if(cantViajando == 0 && (cantSubidos == MAX_BITS || esperando[origen] == 0)) {
            int otro = 1 - origen;

            if (esperando[otro] > 0) {
                this.turnoActual = otro;
                int liberar = Math.min(MAX_BITS, esperando[otro]);
                esperando[otro] -= liberar;
                cantSubidos = liberar;
                cantViajando = liberar;
                puedeCargar[otro].release(liberar);
            } else if (esperando[origen] > 0) {
                turnoActual = origen;
                int liberar = Math.min(MAX_BITS, esperando[origen]);
                esperando[origen] -= liberar;
                cantSubidos = liberar;
                cantViajando = liberar;
                puedeCargar[origen].release(liberar);
            } else {
                turnoActual = -1;
                cantSubidos = 0;
            }
        }
        mutex.release();
    }
}

class Bit implements Runnable {
    private Bus bus;
    private final int origen;
    private final int valor;

    public Bit(Bus unBus, int unOrigen, int unValor) {
        this.bus = unBus;
        this.origen = unOrigen;
        this.valor = unValor;
    }

    public void run() {
        try {
            bus.subir(this.origen);
            bus.viajar();
            bus.bajar(this.origen);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Computadora implements Runnable {
    private final int nombre;
    private Bus bus;

    public Computadora(int num, Bus unBus) {
        this.nombre = num;
        this.bus = unBus;
    }

    public void run() {
        Random r = new Random();
        try {
            while (true) {
                int valor = r.nextInt(2);
                Thread bit = new Thread(new Bit(this.bus, this.nombre, valor), "PC-" + this.nombre + " -Bit-" + valor);
                bit.start();
                Thread.sleep((long)(Math.random() * 500));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

public class envioBits {
    public static void main (String[] args) {
        Bus bus = new Bus();
        Thread compuA = new Thread(new Computadora(0, bus), "A");
        Thread compuB = new Thread(new Computadora(1, bus), "B");
        compuA.start();
        compuB.start();
    }
}
