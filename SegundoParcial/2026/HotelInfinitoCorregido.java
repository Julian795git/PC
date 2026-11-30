import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.locks.*;

class CanalComunicacion {
    private final Lock lockCanal = new ReentrantLock(true);
    private final Condition recepcion = lockCanal.newCondition();
    private final Condition construir = lockCanal.newCondition();

    private int[] habitaciones = new int[10];
    private int cantActual = 0; //Contador que lleva el número de habitaciones creadas por los albañiles para un arreglo correspondiente

    //Ejecutado por los Albañiles
    public void construccion(int lugares) throws InterruptedException {
        lockCanal.lock();
        try {
            //Si el buffer ya llegó a 10, espera a que el recepcionista lo retire 
            while (cantActual == habitaciones.length) {
                construir.await();
            }
            habitaciones[cantActual] = lugares;
            cantActual++;
            System.out.println("Albañil construyó habitación de " + lugares + " lugares (" + cantActual + "/10");

            //Si con esta habitación se llenó el buffer, avisa al recepcionista
            if (cantActual == habitaciones.length) {
                recepcion.signal();
            }
        } finally {
            lockCanal.unlock();
        }
    }

    //Ejecutado por el Recepcionista
    public int[] recepcionar() throws InterruptedException {
        int[] duplicado = null; //PREGUNTAR
        lockCanal.lock();
        try {
            while (cantActual < habitaciones.length) {
                recepcion.await();
            }
            duplicado = this.habitaciones;
            this.habitaciones = new int[10];
            this.cantActual = 0;

            //Despierta a los albañiles que esperaban lugar
            construir.signalAll();
        } finally {
            lockCanal.unlock();
        }
        return duplicado;
    }
}

class HallHotel {
    private final Lock lockHall = new ReentrantLock(true);
    private final Condition[] nivelesPrioridad;
    private final int[] esperandoEnNivel;
    private final Condition finRonda = lockHall.newCondition();

    private int[] disponibilidad;
    private int nivelEnAtencion = -1;
    private int pendientes = 0;
    private int rondaActual = 0;

    public HallHotel(int cantNiveles) {
        this.nivelesPrioridad = new Condition[cantNiveles];
        this.esperandoEnNivel = new int[cantNiveles];
        for (int i = 0; i < cantNiveles; i++) {
            nivelesPrioridad[i] = lockHall.newCondition();
            esperandoEnNivel[i] = 0;
        }
    }

    //Busca de mayor a menor prioridad la primera fila con jefes esperando
    private int buscarMayorPrioridad() {
        int nivelObj = -1;
        int i = nivelesPrioridad.length - 1;
        while (i >= 0 && nivelObj == -1) {
            if (esperandoEnNivel[i] > 0) {
                nivelObj = i;
            }
            i--;
        }
        return nivelObj;
    }

    //Ejecutado por el Recepcionista
    public void ofrecer(int[] lugares) throws InterruptedException {
        lockHall.lock();
        try {
            int nivelObj = buscarMayorPrioridad();

            if (nivelObj != -1) {
                this.disponibilidad = lugares;
                this.nivelEnAtencion = nivelObj;
                this.pendientes = esperandoEnNivel[nivelObj];
                this.rondaActual++;

                System.out.println("Recepcionista ofrece habitaciones a la fila de prioridad " + nivelObj);
                //Notifica únicamente a la fila de mayor prioridad con jefes
                nivelesPrioridad[nivelObj].signalAll();

                //Espera a que todos los jefes despertados revisen el arreglo antes de descartar
                while (this.pendientes > 0) {
                    finRonda.await();
                }

                //Descarta las habitaciones libres sobrantes
                this.disponibilidad = null;
                this.nivelEnAtencion = -1;
            } else {
                System.out.println("No hay jefes esperando. Se descartan las habitaciones");
            }
        } finally {
            lockHall.unlock();
        }
    }

    //Ejecutado por cada jefe; devuelve true si consiguió habitación, false si no 
    public boolean verificarDisp(int nivel, int espacio) throws InterruptedException {
        boolean hallado = false; //PREGUNTAR
        lockHall.lock();
        try {
            int ultimaRonda = this.rondaActual;
            esperandoEnNivel[nivel]++;

            //Espera hasta que notifiquen a su nivel en una ronda nueva
            while (this.nivelEnAtencion != nivel || this.rondaActual == ultimaRonda) {
                nivelesPrioridad[nivel].await();
            }
            esperandoEnNivel[nivel]--;

            //Busca con while una habitación que alcance para las vacantes requeridas
            int i = 0;
            while (i < disponibilidad.length && !hallado) {
                if (disponibilidad[i] >= espacio) {
                    disponibilidad[i] = -1; //Habitación ocupada
                    hallado = true;
                }
                i++;
            }

            //El último jefe en revisar la ronda libera al recepcionista
            pendientes--;
            if (pendientes == 0) {
                finRonda.signal();
            }
        } finally {
            lockHall.unlock();
        }
        return hallado;
    }
}

class Albanil implements Runnable {
    private final CanalComunicacion canal;

    public Albanil(CanalComunicacion canal) {
        this.canal = canal;
    }

    public void run() {
        Random r = new Random();
        try {
            while (true) {
                Thread.sleep(300 + r.nextInt(400));
                int lugares = r.nextInt(10) + 1; //Entre 1 y 10 lugares
                canal.construccion(lugares);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Recepcionista implements Runnable {
    private final CanalComunicacion canal;
    private final HallHotel hotel;

    public Recepcionista(CanalComunicacion canal, HallHotel hotel) {
        this.canal = canal;
        this.hotel = hotel;
    }

    public void run() {
        try {
            while (true) {
                int[] lugares = canal.recepcionar();
                hotel.ofrecer(lugares);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Jefe implements Runnable {
    private final HallHotel hotel;
    private final int pacienciaInicial;
    private int paciencia;
    private final int lugaresAOcupar;
    private int nivel;
    private final int nivelMaximo;

    public Jefe (HallHotel hotel, int paciencia, int lugaresAOcupar, int nivelInicial, int nivelMaximo) {
        this.hotel = hotel;
        this.pacienciaInicial = paciencia;
        this.paciencia = paciencia;
        this.lugaresAOcupar = lugaresAOcupar;
        this.nivel = nivelInicial;
        this.nivelMaximo = nivelMaximo;
    }

    public void run() {
        try {
            boolean alojado = false;
            while (!alojado) {
                alojado = hotel.verificarDisp(this.nivel, this.lugaresAOcupar);

                if (alojado) {
                    System.out.println(Thread.currentThread().getName() + " consiguió habitación de " + lugaresAOcupar + " lugares.");
                } else {
                    this.paciencia--;
                    if (this.paciencia == 0) {
                        if (this.nivel < this.nivelMaximo) {
                            this.nivel++;
                        }
                        this.paciencia = this.pacienciaInicial;
                        System.out.println(Thread.currentThread().getName() + " agotó paciencia y pasó a prioridad " + this.nivel);
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

public class HotelInfinitoCorregido {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        Random r = new Random();

        CanalComunicacion canal = new CanalComunicacion();
        System.out.println("Ingrese la cantidad de niveles de prioridad");
        int niveles = sc.nextInt();
        HallHotel hotel = new HallHotel(niveles);

        Thread recep = new Thread(new Recepcionista(canal, hotel), "Recepcionista");
        recep.start();

        System.out.println("Ingrese cantidad de albañiles");;
        int cantAlb = sc.nextInt();
        Thread[] albaniles = new Thread[cantAlb];
        for (int i = 0; i < cantAlb; i++) {
            albaniles[i] = new Thread(new Albanil(canal), "Albanil-" + (i + 1));
            albaniles[i].start();
        }

        System.out.println("Ingrese la cantidad de jefes");
        int cantJefes = sc.nextInt();
        Thread[] jefes = new Thread[cantJefes];
        for (int j = 0; j < cantJefes; j++) {
            System.out.println("Jefe " + (j + 1) + " - Ingrese paciencia y lugares a ocupar");
            int paciencia = sc.nextInt();
            int lugaresAOcupar = sc.nextInt();
            int nivelInicial = r.nextInt(niveles);
            jefes[j] = new Thread(new Jefe(hotel, paciencia, lugaresAOcupar, nivelInicial, niveles - 1), "Jefe-" + (j + 1));
            jefes[j].start();
        }

        sc.close();
    }
}
