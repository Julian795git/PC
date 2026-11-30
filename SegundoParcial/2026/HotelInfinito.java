//CORRECCIÓN INICIAL: Incompleto: Falta la implementación de los hilos Recepcionista, Jefe y Albañil
import java.util.concurrent.locks.*;
import java.util.Scanner;

class CanalComunicacion {
    private final Lock lockCanal = new ReentrantLock();
    private final Condition recepcion = lockCanal.newCondition();
    private final Condition construir = lockCanal.newCondition();

    private int[] habitaciones = {-1, -1, -1, -1, -1, -1, -1, -1, -1, -1}; //10 habitaciones vacías
    boolean lleno = false; 

    public void construccion(int lugares) throws InterruptedException {
        lockCanal.lock();
        try {
            while (lleno) {
                construir.await();
            }
            boolean hallado = false;
            for (int i = 0; i < habitaciones.length && !hallado; i++) { //CORRECCIÓN: usar while
                if (habitaciones[i] != -1) {
                    habitaciones[i] = lugares;
                    hallado = true;
                }
            }
            if (!hallado) {
                lleno = true;
                recepcion.signal();
            }
        } finally {
            lockCanal.unlock();
        }
    }

    public int[] recepcionar() throws InterruptedException {
        lockCanal.lock();
        try {
            while (!lleno) {
                recepcion.await();
            }
            //int[] duplicado = this.habitaciones;
            //this.habitaciones = {-1, -1, -1, -1, -1, -1, -1, -1, -1, -1};
            this.lleno = false;
        } finally {
            lockCanal.unlock();
        }
        //return duplicado;
        return null;
    }

}

class HallHotel {
    private int[] disponibilidad;
    private final Lock lockHall = new ReentrantLock();
    private final Condition[] nivelesPrioridad = new Condition[10]; //Largo 10 dado para evitar error sintaxis
    boolean notificado = false;
    
    public HallHotel(int cantNiveles) {
        for (int i = 0; i < cantNiveles; i++) {
            nivelesPrioridad[i] = lockHall.newCondition();
        }
    }

    public void ofrecer (int[] lugares) {
        lockHall.lock();
        try {
            this.disponibilidad = lugares;
            System.out.println("Lugares disponibles"); notificado = true;
            for (int i = nivelesPrioridad.length-1; i >= 0; i--) {
                nivelesPrioridad[i].signalAll(); //CORRECCIÓN: Le avisa a todos, solo debería notificar al de mayor prioridad
            }
        } finally {
            lockHall.unlock();
        }
    }

    public void verificarDisp(int paciencia, int nivel, int espacio) throws InterruptedException {
        lockHall.lock();
        try {
            while (!notificado) {
                nivelesPrioridad[nivel].await();
            }
            boolean hallado = false;
            for (int i = 0; i < disponibilidad.length && !hallado; i++) {
                if (disponibilidad[i] >= espacio) {
                    disponibilidad[i] = -1; //reservado
                    hallado = true;
                }
            }
            if (!hallado) {
                paciencia--; //CORRECCIÓN: No se retorna en ningún lugar
            }
        } finally {
            lockHall.unlock();
        }
    }
}

public class HotelInfinito {

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        //CanalComunicacion canal = new CanalComunicacion();
        System.out.println("Ingrese la cantidad de niveles de prioridad");
        //int niveles = sc.nextInt();
        //HallHotel hotel = new HallHotel(niveles);

        //Recepcionista recep = new Recepcionista(); //CORRECCIÓN: falta iniciarlo
        System.out.println("Ingrese cantidad albañiles");
        int cantAlb = sc.nextInt();
        Thread[] albañiles = new Thread[cantAlb];
        for (int i = 0; i < cantAlb; i++) {
            //albañiles[i] = new Thread(new Albañil(canal));
            albañiles[i].start();
        }
        System.out.println("Ingrese la cantidad de jefes");
        int cantJefes = sc.nextInt();
        Thread[] jefes = new Thread[cantJefes];
        for (int j = 0; j < cantJefes; j++) {
            //int paciencia = sc.nextInt();
            //int lugaresAOcupar = sc.nextInt();
            //jefes[j] = new Thread(new Jefe(paciencia, lugaresAOcupar)); //CORRECCIÓN: Falta el recurso compartido
            jefes[j].start();
        }
        sc.close();
    }    
}