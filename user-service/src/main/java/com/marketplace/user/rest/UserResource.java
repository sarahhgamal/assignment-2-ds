package com.marketplace.user.rest;
import com.marketplace.user.beans.UserStatelessBean;
import com.marketplace.user.model.User;
import jakarta.ejb.EJB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;


@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @EJB
    private UserStatelessBean userBean;

    @POST
    @Path("/register")
    public Response register(User user) {
        if (user.getRole() == null) {
            return Response.status(400).entity("{\"error\":\"Role is required\"}").build();
        }
        User created = userBean.register(user);
        return Response.ok(created).build();
    }

    @POST
    @Path("/login")
    public Response login(User loginReq){
        User user = userBean.login(loginReq.getUsername(), loginReq.getPassword());
        if (user == null) {
            return Response.status(401).entity("{\"error\":\"Invalid credentials\"}").build();
        }
        return Response.ok(user).build();
    }

    @GET
    public Response getAllUsers() {
        List<User> users = userBean.getAllUsers();
        return Response.ok(users).build();
    }

    @GET
    @Path("/{id}")
    public Response getUser(@PathParam("id") Long id) {
        User user = userBean.findById(id);
        if (user == null) return Response.status(404).build();
        return Response.ok(user).build();
    }

    @GET
    @Path("/{id}/wallet")
    public Response getWallet(@PathParam("id") Long id) {
        double balance = userBean.getBalance(id);
        return Response.ok("{\"balance\":" + balance + "}").build();
    }

    @PUT
    @Path("/{id}/wallet/add")
    public Response addFunds(@PathParam("id") Long id, Map<String, Double> body) {
        double amount = body.get("amount");
        User user = userBean.addFunds(id, amount);
        return Response.ok(user).build();
    }

    @PUT
    @Path("/{id}/wallet/deduct")
    public Response deductFunds(@PathParam("id") Long id, Map<String, Double> body) {
        double amount = body.get("amount");
        boolean success = userBean.deductFunds(id, amount);
        if (!success) {
            return Response.status(400).entity("{\"error\":\"Insufficient balance\"}").build();
        }
        return Response.ok("{\"success\":true}").build();
    }

    @PUT
    @Path("/{id}/wallet/refund")
    public Response refundFunds(@PathParam("id") Long id, Map<String, Double> body) {
        double amount = body.get("amount");
        userBean.refundFunds(id, amount);
        return Response.ok("{\"success\":true}").build();
    }





}
