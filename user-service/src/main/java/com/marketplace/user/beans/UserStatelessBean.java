package com.marketplace.user.beans;

import com.marketplace.user.model.User;
import jakarta.ejb.Stateless;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;

@Stateless
public class UserStatelessBean {

    @PersistenceContext
    private EntityManager em;

    public User register(User user)
    {
       em.persist(user);
       return user;
    }

    public User login(String username, String password){
        try{
            return em.createQuery(
                            "SELECT u FROM User u WHERE u.username = :username AND u.password = :password",
                            User.class
                    )
                    .setParameter("username", username)
                    .setParameter("password", password)
                    .getSingleResult();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public User findById(Long id){ return em.find(User.class, id);}

    public List<User> getAllUsers() {
        return em.createQuery("SELECT u FROM User u", User.class).getResultList();
    } // for admin

    public User addFunds(Long userId, double amount)
    {
        User user= em.find(User.class, userId);
        if(user == null) {return null;}
        user.setWalletBalance(user.getWalletBalance() + amount);
        return user;
    }

    public boolean deductFunds(Long userId, double amount){
        User user=em.find(User.class, userId);
        if(user==null || user.getWalletBalance() < amount ) return false;
        user.setWalletBalance(user.getWalletBalance() - amount );
        return true;
    } // called by booking service

    public void refundFunds(Long userId, double amount) {
        User user = em.find(User.class, userId);
        if (user != null) {
            user.setWalletBalance(user.getWalletBalance() + amount);
        }
    } // called bby booking failure

    public double getBalance(Long userId) {
        User user = em.find(User.class, userId);
        return user != null ? user.getWalletBalance() : -1;
    }

}
