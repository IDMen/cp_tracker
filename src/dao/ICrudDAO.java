package dao;

import java.sql.SQLException;
import java.util.List;

// Le contrat commun des DAO (chapitre 5, page 19)
public interface ICrudDAO<T> {
    boolean ajouter(T objet) throws SQLException;
    boolean modifier(T objet) throws SQLException;
    boolean supprimer(int id) throws SQLException;
    List<T> trouverTous() throws SQLException;
}
