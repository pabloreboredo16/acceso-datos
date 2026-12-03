package es.aula;

import java.util.List;
import org.hibernate.Session;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

public class MainConsultasTransacciones {

    public static void main(String[] args) {
        try (EntityManagerFactory emf = Persistence.createEntityManagerFactory("aulaPU");
             EntityManager em = emf.createEntityManager()) {

            int categoriaId = 2;

            List<Pelicula> hql = em.createQuery("""
                    select p
                    from Pelicula p join p.categorias c
                    where c.id = :categoria
                    order by p.id
                    """, Pelicula.class)
                .setParameter("categoria", categoriaId)
                .getResultList();

            Session session = em.unwrap(Session.class);
            List<Pelicula> sql = session.createNativeQuery("""
                    select f.*
                    from film f join film_category fc on fc.film_id = f.film_id
                    where fc.category_id = :categoria
                    order by f.film_id
                    """, Pelicula.class)
                .setParameter("categoria", categoriaId)
                .getResultList();

            List<Integer> idsHql = hql.stream().map(Pelicula::getId).toList();
            List<Integer> idsSql = sql.stream().map(Pelicula::getId).toList();
            System.out.println("Coinciden: " + idsHql.equals(idsSql));
        }
    }
}