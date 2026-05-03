package com.marketplace.offer.rest;

import com.marketplace.offer.model.ServiceOffer;
import com.marketplace.offer.repository.OfferRepository;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;

@Path("/offers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class OfferResource {

    private final OfferRepository repo = new OfferRepository();

    @POST
    public Response createOffer(ServiceOffer offer) {
        if (offer.getProviderId() == null || offer.getCategory() == null || offer.getPrice() <= 0) {
            return Response.status(400)
                    .entity("{\"error\":\"providerId, category and price are required\"}")
                    .build();
        }
        ServiceOffer created = repo.create(offer);
        return Response.ok(created).build();
    }

    @GET
    public Response getAllOffers() {
        List<ServiceOffer> offers = repo.findAll();
        return Response.ok(offers).build();
    }

    @GET
    @Path("/{id}")
    public Response getOffer(@PathParam("id") Long id) {
        ServiceOffer offer = repo.findById(id);
        if (offer == null) return Response.status(404).build();
        return Response.ok(offer).build();
    }

    @GET
    @Path("/category/{category}")
    public Response getByCategory(@PathParam("category") String category) {
        List<ServiceOffer> offers = repo.findByCategory(category);
        return Response.ok(offers).build();
    }

    @GET
    @Path("/provider/{providerId}")
    public Response getByProvider(@PathParam("providerId") Long providerId) {
        List<ServiceOffer> offers = repo.findByProvider(providerId);
        return Response.ok(offers).build();
    }

    @GET
    @Path("/provider/{providerId}/completed")
    public Response getCompletedByProvider(@PathParam("providerId") Long providerId) {
        List<ServiceOffer> offers = repo.findCompletedByProvider(providerId);
        return Response.ok(offers).build();
    }

    @PUT
    @Path("/{id}")
    public Response updateOffer(@PathParam("id") Long id, ServiceOffer updated) {
        ServiceOffer existing = repo.findById(id);
        if (existing == null) return Response.status(404).build();

        if (updated.getPrice() > 0) existing.setPrice(updated.getPrice());
        if (updated.getAvailableDate() != null) existing.setAvailableDate(updated.getAvailableDate());
        if (updated.getDescription() != null) existing.setDescription(updated.getDescription());
        if (updated.getStatus() != null) existing.setStatus(updated.getStatus());

        return Response.ok(repo.update(existing)).build();
    }


    // called by booking service when booking is confirmed
    @PUT
    @Path("/{id}/complete")
    public Response completeOffer(@PathParam("id") Long id, Map<String, Object> body) {
        ServiceOffer existing = repo.findById(id);
        if (existing == null) return Response.status(404).build();

        existing.setStatus("COMPLETED");
        existing.setCustomerName((String) body.get("customerName"));
        existing.setCustomerId(Long.valueOf(body.get("customerId").toString()));

        return Response.ok(repo.update(existing)).build();
    }

}
