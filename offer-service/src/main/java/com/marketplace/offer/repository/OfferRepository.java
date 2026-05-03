package com.marketplace.offer.repository;

import com.marketplace.offer.model.ServiceOffer;
import jakarta.persistence.*;
import java.util.List;

public class OfferRepository {

    private static final EntityManagerFactory emf =
            Persistence.createEntityManagerFactory("offerPU");

    private EntityManager getEM(){
        return emf.createEntityManager();
    }

    public ServiceOffer create(ServiceOffer offer){
        EntityManager em= getEM();
        EntityTransaction tx= em.getTransaction();

        try{
            tx.begin(); em.persist(offer); tx.commit();
            return offer;

        } catch (Exception e) {
            tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public ServiceOffer findById(Long id){

        EntityManager em= getEM();
        EntityTransaction tx= em.getTransaction();

        try{
            return em.find(ServiceOffer.class, id);
        } finally {
            em.close();
        }
    }


    public List<ServiceOffer> findAll() {
        EntityManager em = getEM();
        try {
            return em.createQuery("SELECT o FROM ServiceOffer o", ServiceOffer.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOffer> findByCategory(String category) {
        EntityManager em = getEM();
        try {
            return em.createQuery(
                            "SELECT o FROM ServiceOffer o WHERE o.category = :category AND o.status = 'ACTIVE'",
                            ServiceOffer.class)
                    .setParameter("category", category)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOffer> findByProvider(Long providerId) {
        EntityManager em = getEM();
        try {
            return em.createQuery(
                            "SELECT o FROM ServiceOffer o WHERE o.providerId = :pid",
                            ServiceOffer.class)
                    .setParameter("pid", providerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOffer> findCompletedByProvider(Long providerId) {
        EntityManager em = getEM();
        try {
            return em.createQuery(
                            "SELECT o FROM ServiceOffer o WHERE o.providerId = :pid AND o.status = 'COMPLETED'",
                            ServiceOffer.class)
                    .setParameter("pid", providerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public ServiceOffer update(ServiceOffer offer) {
        EntityManager em = getEM();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ServiceOffer updated = em.merge(offer);
            tx.commit();
            return updated;
        } catch (Exception e) {
            tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
