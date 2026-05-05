package com.marketplace.notification.rest;

import com.marketplace.notification.model.Notification;
import com.marketplace.notification.repository.NotificationRepository;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;

@Path("/notifications")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class NotificationResource {

    private final NotificationRepository repo = new NotificationRepository();

    // POST /api/notifications — booking service calls this
    @POST
    public Response createNotification(Notification notification) {
        Notification saved = repo.save(notification);
        return Response.ok(saved).build();
    }

    // GET /api/notifications/{userId} — user views their notifications
    @GET
    @Path("/{userId}")
    public Response getByUser(@PathParam("userId") Long userId) {
        List<Notification> notifications = repo.findByUserId(userId);
        return Response.ok(notifications).build();
    }

    // GET /api/notifications — admin views all
    @GET
    public Response getAll() {
        List<Notification> notifications = repo.findAll();
        return Response.ok(notifications).build();
    }
}