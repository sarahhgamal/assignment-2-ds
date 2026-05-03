package com.marketplace.user.rest;
import com.marketplace.user.beans.CategorySingletonBean;
import jakarta.ejb.EJB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

@Path("/categories")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CategoryResource { // asks the bean to do the actual work. the bean is the brain

    @EJB
    private CategorySingletonBean categoryBean;

    @GET
    public Response getAll() {
        return Response.ok(categoryBean.getAll()).build();
    }

    @POST
    public Response addCategory(Map<String, String> body) {
        String name = body.get("name");
        if (name == null || name.isEmpty()) {
            return Response.status(400).entity("{\"error\":\"Name required\"}").build();
        }
        categoryBean.addCategory(name);
        return Response.ok("{\"message\":\"Category added\"}").build();
    }

}
