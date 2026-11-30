import java.util.Random;
import java.util.concurrent.Semaphore;

class CampoGirasoles {
    
    //Semáforo para que los capitants tomen el mando de a uno por vez
    private final Semaphore semCapitant = new Semaphore(1, true);
    //Exclusión mutua para proteger los contadores compartidos
    private final Semaphore mutex = new Semaphore(1, true);
    //Arreglo de semáforos de convocatoria: 0: Sargento alado, 1 = hormicabo
    //Se inicializan una sola vez en 0 (NUNCA HACER new Semaphore en ejecución)
    private final Semaphore[] semConvocatoria = { new Semaphore(0, true), new Semaphore(0, true)};
    //Avisa al capitant cuando toda la formación está completa
    private final Semaphore semFormacionCompleta = new Semaphore(0);
    //Retiene a los soldados en formación hasta la orden de ataque del capitant
    private final Semaphore semOrdenAtaque = new Semaphore(0);

    private int totalSoldados = 0;
    private int faltanFormar = 0;
    private int faltanSalirAlAtaque = 0;

    //El capitant decide las cantidades en su run() y las pasa por parámetro
    public void tomarMando(int cantAlados, int cantHormicabos) throws InterruptedException {
        semCapitant.acquire();

        mutex.acquire();
        this.totalSoldados = cantAlados + cantHormicabos;
        this.faltanFormar = this.totalSoldados;
        //Se cuentan los soldados + el capitant para asegurar que todos salgan antes del próximo turno
        this.faltanSalirAlAtaque = this.totalSoldados + 1;
        mutex.release();

        System.out.println("Capitant " + Thread.currentThread().getName() + " toma el mando, convocando " + cantAlados + " sargentos y " + cantHormicabos + " hormicabos.");

        //Convoca exactamente a la cantidad elegida de cada rango
        //Si todavía no llegaron suficientes, los permisos quedan disponibles para cuando lleguen
        semConvocatoria[0].release(cantAlados);
        semConvocatoria[1].release(cantHormicabos);

        //Espera a que se complete la formación
        semFormacionCompleta.acquire();
    }

    //Ejecutado por Sargento (rango = 0) y Hormicabo (rango = 1)
    public void formacion(int rango) throws InterruptedException {
        //1. Espera en campo de girasoles hasta ser convocado (sin sostener mutex)
        semConvocatoria[rango].acquire();

        //2. Se ubica en formación y actualiza el contador bajo exclusión mutua
        mutex.acquire();
        this.faltanFormar--;
        if (this.faltanFormar == 0) {
            semFormacionCompleta.release(); //Último en formarse avisa al capitant 
        }
        mutex.release();

        //3. Espera en formación la orden de ataque del capitant
        semOrdenAtaque.acquire();
    }

    //Ejecutado por el Capitant cuando la formación está completa
    public void ordenarAtaque() {
        System.out.println("Capitant " + Thread.currentThread().getName() + " ordena el ataque!");
        //Libera a todo el grupo a la vez
        semOrdenAtaque.release(this.totalSoldados);
    }

    //Ejecutado por todas las hormigas del grupo (soldados y capitant) al salir al ataque
    public void salirAlAtaque() throws InterruptedException {
        mutex.acquire();
        this.faltanSalirAlAtaque--;
        if (this.faltanSalirAlAtaque == 0) {
            //La última hormiga del grupo que sale al ataque avisa al siguiente capitant
            System.out.println("Última hormiga salió al ataque. Habilitando siguiente capitant");
            semCapitant.release();
        }
        mutex.release();
    }
}

class Capitant implements Runnable {
    private final CampoGirasoles campo;

    public Capitant(CampoGirasoles unCampo) {
        this.campo = unCampo;
    }

    public void run() {
        Random rand = new Random();
        try {
            //La decisión de cantidades es responsabilidad del Capitant (mínimo 1 de cada rango)
            int cantAlados = rand.nextInt(5) + 1;
            int cantHormicabos = rand.nextInt(5) + 1;

            campo.tomarMando(cantAlados, cantHormicabos);
            campo.ordenarAtaque();
            campo.salirAlAtaque();

            //Simula el ataque y termina su vida
            System.out.println("Capitant " + Thread.currentThread().getName() + " atacando!");
            Thread.sleep((long)(Math.random()) * 1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Sargento implements Runnable {
    private final CampoGirasoles campo;
    private final int rango = 0; //Índice 0 en semConvocatoria

    public Sargento (CampoGirasoles unCampo) {
        this.campo = unCampo;
    }

    public void run() {
        try {
            campo.formacion(this.rango);
            campo.salirAlAtaque();

            //Simula el ataque y termina su vida
            System.out.println("Sargento " + Thread.currentThread().getName() + " atacando!");
            Thread.sleep((long)(Math.random()) * 1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Hormicabo implements Runnable {
    private final CampoGirasoles campo;
    private final int rango = 1; //Índice 1 en semConvocatoria

    public Hormicabo(CampoGirasoles unCampo) {
        this.campo = unCampo;
    }

    public void run() {
        try {
            campo.formacion(this.rango);
            campo.salirAlAtaque();

            //Simula ataque y termina su vida
            System.out.println("Hormicabo " + Thread.currentThread().getName() + " atacando !");
            Thread.sleep((long)(Math.random() * 1500));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

public class GuerraHormigasCorregido {
    public static void main(String[] args) {
        Random rand = new Random();
        CampoGirasoles campo = new CampoGirasoles();
        int i = 0;

        while (true) {
            int tipo = rand.nextInt(3); //0, 1, 2
            if (tipo == 0) {
                Thread capitant = new Thread(new Capitant(campo), "Cap-" + i);
                capitant.start();
            } else if (tipo == 1) {
                Thread sargento = new Thread(new Sargento(campo), "Sarg-" + i);
                sargento.start();
            } else {
                Thread hormicabo = new Thread(new Hormicabo(campo), "Horm-" + i);
                hormicabo.start();
            }
            i++;
            
            //EXTRA PARA RENDIMIENTO:
            /*
            try {
                Thread.sleep(200); //Pausa para no saturar la JVM creando hilos infinitos
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            */
        }
    }
}
