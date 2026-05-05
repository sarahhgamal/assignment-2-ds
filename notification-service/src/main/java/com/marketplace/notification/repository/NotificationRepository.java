package com.marketplace.notification.repository;

import com.marketplace.notification.model.Notification;
import jakarta.persistence.*;
import java.util.List;

public class NotificationRepository {

    private static final EntityManagerFactory emf =
            Persistence.createEntityManagerFactory("notificationPU");

    private EntityManager getEM() {
        return emf.createEntityManager();
    }

    public Notification save(Notification notification) {
        EntityManager em = getEM();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(notification);
            tx.commit();
            return notification;
        } catch (Exception e) {
            tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public List<Notification> findByUserId(Long userId) {
        EntityManager em = getEM();
        try {
            return em.createQuery(
                            "SELECT n FROM Notification n WHERE n.userId = :uid ORDER BY n.createdAt DESC",
                            Notification.class)
                    .setParameter("uid", userId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Notification> findAll() {
        EntityManager em = getEM();
        try {
            return em.createQuery(
                            "SELECT n FROM Notification n ORDER BY n.createdAt DESC",
                            Notification.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}