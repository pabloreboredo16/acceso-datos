package es.aula;

import java.math.BigDecimal;
import java.util.List;
import org.hibernate.Session;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import jakarta.persistence.Tuple;

public class MainEjerciciosApuntesHibernate {

    public static void main(String[] args) {
        try (EntityManagerFactory emf = Persistence.createEntityManagerFactory("aulaPU")) {

            try (EntityManager em = emf.createEntityManager()) {
                Session sesion = em.unwrap(Session.class);

                // 1. VERIFICA EL PUNTO DE PARTIDA
                // aulaPU es el nombre de la unidad de persistencia definida en persistence.xml 
                // que agrupa la configuración de conexión, el proveedor Hibernate y las entidades mapeadas

                // La base de datos sakila se define en la propiedad 
                // jakarta.persistence.jdbc.url de persistence.xml

                System.out.println("1. PUNTO DE PARTIDA");
                Object base = em.createNativeQuery("SELECT DATABASE()").getSingleResult();
                System.out.println("Base de datos: " + base);

                Pelicula existente = em.find(Pelicula.class, 1);
                System.out.println("ID 1 (existente): " + (existente == null
                    ? "No existe"
                    : existente.getId() + " | " + existente.getTitulo() + " | " + existente.getTarifa()));

                Pelicula inexistente = em.find(Pelicula.class, 9999);
                System.out.println("ID 9999 (inexistente): " + (inexistente == null
                    ? "Sin fila para ID 9999"
                    : inexistente.getTitulo()));

                // 2. COMBINA FILTROS Y PARÁMETROS
                System.out.println("\n2. FILTROS Y PARÁMETROS");
                List<Integer> idiomas = List.of(1, 2);
                String hqlFiltros = """
                        from Pelicula p
                        where p.titulo ilike :patron
                          and p.tarifa between :minima and :maxima
                          and p.idiomaId in (:idiomas)
                        order by p.titulo, p.id
                        """;

                List<Pelicula> filtradas = sesion.createSelectionQuery(hqlFiltros, Pelicula.class)
                    .setParameter("patron", "b%")
                    .setParameter("minima", new BigDecimal("0.99"))
                    .setParameter("maxima", new BigDecimal("2.99"))
                    .setParameterList("idiomas", idiomas)
                    .getResultList();

                System.out.println("Total películas encontradas: " + filtradas.size());
                for (Pelicula p : filtradas) {
                    System.out.println(p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa() + " | Idioma: " + p.getIdiomaId());
                }

                // 3. COMPARA DOS PÁGINAS 
                System.out.println("\n3. COMPARA DOS PÁGINAS");
                int tamano = 5;
                for (int numeroPagina = 1; numeroPagina <= 2; numeroPagina++) {
                    int inicio = (numeroPagina - 1) * tamano;
                    System.out.println("Página " + numeroPagina + " (desplazamiento = " + inicio + "):");

                    List<Pelicula> pagina = sesion.createSelectionQuery(hqlFiltros, Pelicula.class)
                        .setParameter("patron", "b%")
                        .setParameter("minima", new BigDecimal("0.99"))
                        .setParameter("maxima", new BigDecimal("2.99"))
                        .setParameterList("idiomas", idiomas)
                        .setFirstResult(inicio)
                        .setMaxResults(tamano)
                        .getResultList();

                    if (pagina.isEmpty()) {
                        System.out.println("  (Página vacía)");
                    } else {
                        for (Pelicula p : pagina) {
                            System.out.println("  " + p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa());
                        }
                    }
                }

                // 4. AGRUPA Y PROYECTA
                // La condición del contador va en HAVING porque filtra grupos 
                // después del GROUP BY usando funciones de agregación

                System.out.println("\n4. AGRUPA Y PROYECTA");
                List<Tuple> resumen = sesion.createSelectionQuery("""
                        select i.nombre as idioma,
                               count(p) as total,
                               max(p.tarifa) as tarifaMaxima
                        from Pelicula p
                        join p.idioma i
                        group by i.id, i.nombre
                        having count(p) >= :minimo
                        order by count(p) desc, i.id
                        """, Tuple.class)
                    .setParameter("minimo", 2L)
                    .getResultList();

                for (Tuple fila : resumen) {
                    System.out.println(fila.get("idioma", String.class)
                        + " | Total: " + fila.get("total", Long.class)
                        + " | Tarifa máxima: " + fila.get("tarifaMaxima", BigDecimal.class));
                }
            }

            // 5. COMPRUEBA ESCRITURA Y LECTURA
            System.out.println("\n5. ESCRITURA Y LECTURA");
            int id;
            try (EntityManager em = emf.createEntityManager()) {
                EntityTransaction tx = em.getTransaction();
                try {
                    tx.begin();
                    // id = alta(em);
                    // id = setterConfirmado(em);
                    // id = pruebaRollback(em);
                    id = updateHql(em);

                    tx.commit();
                    // em.flush();
                    // tx.rollback();
                } catch (RuntimeException e) {
                    if (tx.isActive()) {
                        tx.rollback();
                    }
                    throw e;
                }
            }

            try (EntityManager em = emf.createEntityManager()) {
                Pelicula p = em.find(Pelicula.class, id);
                System.out.println("Resultado en BD: " + (p == null
                        ? "Sin fila para ID " + id
                        : id + " | " + p.getTitulo() + " | " + p.getTarifa()));
            }
        }
    }

    // 5.1 ALTA
    private static int alta(EntityManager em) {
        int idiomaId = 1;
        if (em.find(Idioma.class, idiomaId) == null) {
            throw new IllegalStateException("El idioma debe existir");
        }
        Pelicula nueva = new Pelicula("PRACTICA HQL 2DAM", idiomaId, new BigDecimal("2.99"));
        em.persist(nueva);
        em.flush();
        return nueva.getId();
    }

    // 5.2 SETTER CONFIRMADO
    private static int setterConfirmado(EntityManager em) {
        int id = 1001;
        Pelicula p = em.find(Pelicula.class, id);
        if (p == null || !"PRACTICA HQL 2DAM".equals(p.getTitulo())) {
            throw new IllegalStateException("Comprueba el ID de tu película");
        }
        p.setTarifa(new BigDecimal("3.49"));
        return id;
    }

    // 5.3 PRUEBA CON ROLLBACK
    private static int pruebaRollback(EntityManager em) {
        int id = 1001;
        Pelicula p = em.find(Pelicula.class, id);
        if (p == null || !"PRACTICA HQL 2DAM".equals(p.getTitulo())) {
            throw new IllegalStateException("Comprueba el ID de tu película");
        }
        p.setTarifa(new BigDecimal("4.49"));
        return id;
    }

    // 5.4 UPDATE HQL
    private static int updateHql(EntityManager em) {
        int id = 1001;
        Session sesion = em.unwrap(Session.class);
        int total = sesion.createMutationQuery("""
                update Pelicula p
                set p.tarifa = :tarifa
                where p.id = :id and p.titulo = :titulo
                """)
            .setParameter("tarifa", new BigDecimal("3.99"))
            .setParameter("id", id)
            .setParameter("titulo", "PRACTICA HQL 2DAM")
            .executeUpdate();
        if (total != 1) {
            throw new IllegalStateException("Entidades afectadas: " + total);
        }
        System.out.println("Entidades afectadas: " + total);
        return id;
    }
}