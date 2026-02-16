package services;

import java.util.List;

public interface Iservice<T> {
    void ajouter(T t);
    void supprimer(T t);
    void modifier(T t);
    List<T> recuperer();
}