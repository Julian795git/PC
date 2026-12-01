package SegundoParcial.Recu2025;

import java.util.concurrent.locks.*;
import java.util.Random;

// Recurso compartido 1: solo gestiona los ingredientes (Productor-Consumidor)
class Mesa {
    private final Lock lockMesa = new ReentrantLock(true);
    private final Condition hayIngredientes = lockMesa.newCondition();

    private int cantTomates = 0;
    private int cantQueso = 0;

    // Método del Padre: espera si falta tomate O falta queso
    public void tomarIngredientes() throws InterruptedException {
        lockMesa.lock();
        try {
            while (this.cantTomates < 2 || this.cantQueso < 8) {
                hayIngredientes.await();
            }
            this.cantTomates -= 2;
            this.cantQueso -= 8;
            System.out.println("Padre tomó 2 tomates y 8 de muzzarella de la mesa.");
        } finally {
            lockMesa.unlock();
        }
    }

    // Método del Hermano menor
    public void ponerTomates(int tomates) {
        lockMesa.lock();
        try {
            this.cantTomates += tomates;
            if (this.cantTomates >= 2 && this.cantQueso >= 8) {
                hayIngredientes.signal();
            }
        } finally {
            lockMesa.unlock();
        }
    }

    // Método del Hermano del medio
    public void ponerQueso(int queso) {
        lockMesa.lock();
        try {
            this.cantQueso += queso;
            if (this.cantTomates >= 2 && this.cantQueso >= 8) {
                hayIngredientes.signal();
            }
        } finally {
            lockMesa.unlock();
        }
    }
}

// Recurso compartido 2: coordina el circuito completo de a 1 cliente y 1 pizza por vez
class Local {
    private final Lock lockLocal = new ReentrantLock(true);

    private final Condition esperaFila = lockLocal.newCondition();
    private final Condition esperaMadrePedido = lockLocal.newCondition();
    private final Condition esperaPadre = lockLocal.newCondition();
    private final Condition esperaMayor = lockLocal.newCondition();
    private final Condition esperaMadreHorno = lockLocal.newCondition();
    private final Condition esperaClientePizza = lockLocal.newCondition();

    private boolean atendiendoCliente = false;
    private boolean hayPedido = false;
    private boolean ordenAlPadre = false;
    private boolean pizzaCruda = false;
    private boolean pizzaCocida = false;
    private boolean pizzaEntregada = false;

    // 1 y 6. Cliente: hace fila, pide, espera su pizza y al retirarse libera el lugar
    public void pedirYRecibirPizza() throws InterruptedException {
        lockLocal.lock();
        try {
            // Espera su turno en la fila (de a un cliente por vez)
            while (this.atendiendoCliente) {
                esperaFila.await();
            }
            this.atendiendoCliente = true;
            this.hayPedido = true;
            System.out.println(Thread.currentThread().getName() + " pide una pizza a la madre.");
            esperaMadrePedido.signal();

            // Espera a que la madre le entregue la pizza en la caja
            while (!this.pizzaEntregada) {
                esperaClientePizza.await();
            }
            this.pizzaEntregada = false;
            System.out.println(Thread.currentThread().getName() + " recibió su pizza y se retira.");

            // Libera el mostrador para el próximo cliente de la fila
            this.atendiendoCliente = false;
            esperaFila.signal();
        } finally {
            lockLocal.unlock();
        }
    }

    // 2. Madre (parte 1): recepciona al cliente y le avisa al padre
    public void recibirCliente() throws InterruptedException {
        lockLocal.lock();
        try {
            while (!this.hayPedido) {
                esperaMadrePedido.await();
            }
            this.hayPedido = false;
            this.ordenAlPadre = true;
            System.out.println("Madre tomó el pedido y le avisa al padre.");
            esperaPadre.signal();
        } finally {
            lockLocal.unlock();
        }
    }

    // 3a. Padre (parte 1): espera el aviso de la madre antes de ir a la Mesa
    public void esperarOrden() throws InterruptedException {
        lockLocal.lock();
        try {
            while (!this.ordenAlPadre) {
                esperaPadre.await();
            }
            this.ordenAlPadre = false;
        } finally {
            lockLocal.unlock();
        }
    }

    // 3b. Padre (parte 2): luego de tomar ingredientes de Mesa y amasar, deja la pizza cruda
    public void dejarPizzaCruda() {
        lockLocal.lock();
        try {
            this.pizzaCruda = true;
            System.out.println("Padre dejó la pizza lista para el horno.");
            esperaMayor.signal();
        } finally {
            lockLocal.unlock();
        }
    }

    // 4a. Hermano mayor (parte 1): toma la pizza cruda para meterla al horno
    public void tomarPizzaParaHorno() throws InterruptedException {
        lockLocal.lock();
        try {
            while (!this.pizzaCruda) {
                esperaMayor.await();
            }
            this.pizzaCruda = false;
            System.out.println("Hermano mayor metió la pizza al horno.");
        } finally {
            lockLocal.unlock();
        }
    }

    // 4b. Hermano mayor (parte 2): luego de hornear (sleep), se la entrega a la madre
    public void entregarPizzaCocida() {
        lockLocal.lock();
        try {
            this.pizzaCocida = true;
            System.out.println("Hermano mayor sacó la pizza del horno y se la da a la madre.");
            esperaMadreHorno.signal();
        } finally {
            lockLocal.unlock();
        }
    }

    // 5. Madre (parte 2): recibe la pizza cocida, la mete en la caja y la entrega al cliente
    public void entregarPizzaAlCliente() throws InterruptedException {
        lockLocal.lock();
        try {
            while (!this.pizzaCocida) {
                esperaMadreHorno.await();
            }
            this.pizzaCocida = false;
            this.pizzaEntregada = true;
            System.out.println("Madre guardó la pizza en la caja y se la entrega al cliente.");
            esperaClientePizza.signal();
        } finally {
            lockLocal.unlock();
        }
    }
}

// ==========================================
// HILOS DE LA FAMILIA Y CLIENTES
// ==========================================

class Cliente implements Runnable {
    private final Local local;

    public Cliente(Local unLocal) {
        this.local = unLocal;
    }

    @Override
    public void run() {
        try {
            // El cliente hace fila, pide, recibe su pizza y se retira (no es bucle infinito)
            local.pedirYRecibirPizza();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Madre implements Runnable {
    private final Local local;

    public Madre(Local unLocal) {
        this.local = unLocal;
    }

    @Override
    public void run() {
        try {
            while (true) {
                local.recibirCliente();
                local.entregarPizzaAlCliente();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Padre implements Runnable {
    private final Local local;
    private final Mesa mesa;

    public Padre(Local unLocal, Mesa unaMesa) {
        this.local = unLocal;
        this.mesa = unaMesa;
    }

    @Override
    public void run() {
        Random r = new Random();
        try {
            while (true) {
                local.esperarOrden();
                mesa.tomarIngredientes();
                // Simula hacer la masa y armar la pizza
                Thread.sleep(500 + r.nextInt(500));
                local.dejarPizzaCruda();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class HermanoMenor implements Runnable {
    private final Mesa mesa;

    public HermanoMenor(Mesa unaMesa) {
        this.mesa = unaMesa;
    }

    @Override
    public void run() {
        Random r = new Random();
        try {
            while (true) {
                // Simula cortar tomates en rodajas
                Thread.sleep(300 + r.nextInt(400));
                int rodajas = 1 + r.nextInt(2); // Coloca 1 o 2 rodajas por vez
                mesa.ponerTomates(rodajas);
                System.out.println("Hermano menor dejó " + rodajas + " rodaja(s) de tomate en la mesa.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class HermanoMedio implements Runnable {
    private final Mesa mesa;

    public HermanoMedio(Mesa unaMesa) {
        this.mesa = unaMesa;
    }

    @Override
    public void run() {
        Random r = new Random();
        try {
            while (true) {
                // Simula buscar muzzarella en la heladera y separarla en porciones
                Thread.sleep(400 + r.nextInt(400));
                int porciones = 2 + r.nextInt(3); // Coloca entre 2 y 4 porciones por vez
                mesa.ponerQueso(porciones);
                System.out.println("Hermano del medio dejó " + porciones + " porciones de muzzarella en la mesa.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class HermanoMayor implements Runnable {
    private final Local local;

    public HermanoMayor(Local unLocal) {
        this.local = unLocal;
    }

    @Override
    public void run() {
        Random r = new Random();
        try {
            while (true) {
                local.tomarPizzaParaHorno();
                // Simula el tiempo de cocción en el horno
                Thread.sleep(800 + r.nextInt(700));
                local.entregarPizzaCocida();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

// ==========================================
// CLASE PRINCIPAL (MAIN)
// ==========================================

public class PizzaNeuquina {
    public static void main(String[] args) {
        Mesa mesa = new Mesa();
        Local local = new Local();
        Random r = new Random();

        // Inicio de los 5 integrantes de la familia
        Thread madre = new Thread(new Madre(local), "Madre");
        Thread padre = new Thread(new Padre(local, mesa), "Padre");
        Thread menor = new Thread(new HermanoMenor(mesa), "HermanoMenor");
        Thread medio = new Thread(new HermanoMedio(mesa), "HermanoMedio");
        Thread mayor = new Thread(new HermanoMayor(local), "HermanoMayor");

        madre.start();
        padre.start();
        menor.start();
        medio.start();
        mayor.start();

        // Llegada escalonada de clientes al local
        int cantClientes = 10;
        for (int i = 1; i <= cantClientes; i++) {
            Thread cliente = new Thread(new Cliente(local), "Cliente-" + i);
            cliente.start();
            try {
                Thread.sleep(200 + r.nextInt(600));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}