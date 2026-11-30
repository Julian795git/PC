import java.util.concurrent.Semaphore;
import java.util.Random;

class CampoGirasoles {

    private Semaphore semGuerra = new Semaphore(0);
    private Semaphore mutex = new Semaphore(1);
    private Semaphore semCapitant = new Semaphore(1);
    private Semaphore semAlado, semHormicabo;
    private int[] arrHormigas = new int[3];
    //1: capitant, 2: Sargento alado, 3: Hormicabo
    private int cantAlados = 0, cantHormicabos = 0;
    private Semaphore semFormacion = new Semaphore(0);

    public void entrarCampo(int rango) throws InterruptedException {
        mutex.acquire();
        arrHormigas[rango]++; // CORRECCIÓN: [rango - 1]
        System.out.println("Nueva hormiga de rango " + rango + " llegó.");
        mutex.release();
    }

    public void tomarMando() throws InterruptedException {
        semCapitant.acquire();
        //Inicio bloque CORRECCIÓN
        //Random cantAlado = new Random();
        //Random cantHormicabo = new Random();
        //cantAlado.nextInt(5) + 1; //cantRandom entre 1 y 5
        //cantHormicabo.nextInt(5) + 1; //lo mismo de arriba
        //Fin bloque CORRECCIÓN
        //CORRECCIÓN: [bloque] debería hacerlo en el RUN de capitant y pasarlo por parámetro

        //this.cantAlados = cantAlado;
        //this.cantHormicabos = cantHormicabo;
        //this.semAlado = new Semaphore(cantAlado);
        //this.semHormicabo = new Semaphore(cantHormicabo);
        semFormacion.release();
    }

    public void formacion(int rango) throws InterruptedException {
        semFormacion.acquire();
        if (rango == 1) { //rango = sargento alado
            if (arrHormigas[1] > 0) { //CORRECCIÓN: No necesita preguntar eso, por el uso del semáforo genérico
                semAlado.acquire(); //Marcador CORRECCIÓN 1
                arrHormigas[1]--;
                cantAlados--;
            }
        } else if (rango == 2) { //rango = hormicabo    
            if (arrHormigas[2] > 0) { //CORRECCIÓN: Lo mismo que arriba, no necesita preguntar eso.
                semHormicabo.acquire(); //Marcador CORRECCIÓN 2
                arrHormigas[2]--;
                cantHormicabos--;
            }
        }
        //CORRECCIÓN: Marcador CORRECCIÓN 1 y 2 hacen lo mismo con distinto semáforo y distinto elemento del arreglo. Podría tener los emáforos en un arreglo (y mejor)

        if (this.cantAlados == 0 && this.cantHormicabos == 0) {
            semGuerra.release();
        } else  {
            semFormacion.release();
        }
    }

    public void guerra() throws InterruptedException {
        semGuerra.acquire();
        System.out.println("Grupo listo para la guerra. ¡A pelear!");
        mutex.acquire();
        arrHormigas[0]--; //eliminar capitant actual
        mutex.release();
        semCapitant.release();
        //CORRECCIÓN: Falta la comunicación con los soldados para que vayan a la guerra
    }
}

class Capitant implements Runnable {
    
    private CampoGirasoles campo;
    private final int rango = 0;

    public Capitant(CampoGirasoles unCampo) {
        this.campo = unCampo;
    }

    public void run() {
        try {
            campo.entrarCampo(rango);
            campo.tomarMando();
            campo.guerra();
            Thread.sleep((long)(Math.random()*2000));
            System.out.println("Guerra finalizada del grupo del Capitant " + Thread.currentThread().getName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Sargento implements Runnable {
    private CampoGirasoles campo;
    private final int rango = 1;

    public Sargento (CampoGirasoles unCampo) {
        this.campo = unCampo;
    }

    public void run() {
        try {
            campo.entrarCampo(rango);
            campo.formacion(rango);
            //CORRECCIÓN: Falta "ir a la guerra"
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Hormicabo implements Runnable {
    //private CampoGirasoles campo;
    //private final int rango = 2;

    public Hormicabo (CampoGirasoles unCampo) {
        //this.campo = unCampo;
    }

    public void run() {
        //campo.entrarCampo(rango);
        // campo.formacion(rango);
        //CORRECCIÓN: Falta "ir a la guerra"
    }
}

public class GuerraHormigas {    
    public static void main(String[] args) {
        Random rango = new Random();
        CampoGirasoles campo = new CampoGirasoles();
        // int i = 0;
        while (true) {
            rango.nextInt(3); //Random de 0 a 2
            // if (rango == 0) {
                Thread capitant = new Thread(new Capitant(campo));
                capitant.start();
            // } else if (rango == 1) {
                Thread sargento = new Thread(new Sargento(campo));
                sargento.start();
            // } else { 
                Thread hormicabo = new Thread(new Hormicabo(campo));
                hormicabo.start();
            // }
        }
    }
}
