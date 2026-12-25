package ui;

import java.awt.Component;
import java.sql.SQLException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.SwingWorker;
import util.Messages;

// Exécute un travail long (API) sans geler la fenêtre
public class Tache<T> extends SwingWorker<T, Void> {

    private final Component parent;
    private final JButton bouton;
    private final String texteBouton;
    private final Callable<T> travail;
    private final Consumer<T> suite;

    public Tache(Component parent, JButton bouton, Callable<T> travail,
            Consumer<T> suite) {
        this.parent = parent;
        this.bouton = bouton;
        this.texteBouton = bouton.getText();
        this.travail = travail;
        this.suite = suite;
        bouton.setEnabled(false);
        bouton.setText("Patientez...");
    }

    @Override
    protected T doInBackground() throws Exception {
        return travail.call();              // hors du thread de l'interface
    }

    @Override
    protected void done() {                 // de retour dans l'interface
        bouton.setText(texteBouton);
        bouton.setEnabled(true);
        try {
            suite.accept(get());
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            echec(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected void echec(Throwable cause) {
        Style.erreur(parent, cause instanceof SQLException sql
                ? Messages.sql(sql) : cause.getMessage());
    }
}
