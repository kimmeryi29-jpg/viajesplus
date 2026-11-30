package co.viajesplus.adapter.rest;

import co.viajesplus.adapter.rest.dto.ApiDtos.*;
import co.viajesplus.application.CatalogService;
import co.viajesplus.application.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catálogo y cotización")
public class CatalogApiController {

    private final CatalogService catalog;
    private final CurrentUserProvider currentUser;

    public CatalogApiController(CatalogService catalog, CurrentUserProvider currentUser) {
        this.catalog = catalog;
        this.currentUser = currentUser;
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario autenticado y su rol (HU-06)")
    public MeResponse me() {
        return MeResponse.of(currentUser.require());
    }

    @GetMapping("/packages")
    @Operation(summary = "Paquetes con sus próximas salidas")
    public List<PackageResponse> packages() {
        return catalog.packages().stream()
                .map(p -> PackageResponse.of(p, catalog.upcomingDepartures(p.getId()))).toList();
    }

    @GetMapping("/packages/{id}")
    public PackageResponse tourPackage(@PathVariable Long id) {
        return PackageResponse.of(catalog.tourPackage(id), catalog.upcomingDepartures(id));
    }

    @GetMapping("/packages/{id}/quote")
    @PreAuthorize("hasAnyRole('CLIENTE','ASESOR','AGENTE','GERENTE')")
    @Operation(summary = "Cotizar un paquete (HU-11, HU-12 · RN-01: tarifa × viajeros)")
    public QuoteResponse quote(@PathVariable Long id, @RequestParam(required = false) Integer travelers) {
        return QuoteResponse.of(id, catalog.quote(id, travelers));
    }
}
