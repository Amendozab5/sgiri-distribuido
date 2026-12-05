package com.sgiri.directorio.web;

import com.sgiri.comun.web.PageResponse;
import com.sgiri.comun.web.ProblemException;
import com.sgiri.directorio.domain.CatalogoItem;
import com.sgiri.directorio.domain.Cliente;
import com.sgiri.directorio.domain.Sucursal;
import com.sgiri.directorio.domain.Tecnico;
import com.sgiri.directorio.repo.CatalogoItemRepository;
import com.sgiri.directorio.repo.ClienteRepository;
import com.sgiri.directorio.repo.SucursalRepository;
import com.sgiri.directorio.repo.TecnicoRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
public class DirectorioController {

    private final TecnicoRepository tecnicos;
    private final ClienteRepository clientes;
    private final SucursalRepository sucursales;
    private final CatalogoItemRepository catalogo;

    public DirectorioController(TecnicoRepository tecnicos, ClienteRepository clientes,
                                SucursalRepository sucursales, CatalogoItemRepository catalogo) {
        this.tecnicos = tecnicos;
        this.clientes = clientes;
        this.sucursales = sucursales;
        this.catalogo = catalogo;
    }

    @GetMapping("/technicians")
    public PageResponse<DirectorioDtos.TechnicianResponse> listarTecnicos(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize,
            @RequestParam(required = false) Boolean available,
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) String zone) {
        List<Tecnico> filtrados = tecnicos.findAll().stream()
                .filter(t -> available == null || t.isAvailable() == available)
                .filter(t -> specialty == null || t.getSpecialties().contains(specialty))
                .filter(t -> zone == null || t.getZone().contains(zone))
                .sorted(Comparator.comparingInt(Tecnico::getOpenTickets))
                .toList();
        return paginar(filtrados.stream().map(this::toResponse).toList(), page, pageSize);
    }

    @PostMapping("/technicians")
    @ResponseStatus(HttpStatus.CREATED)
    public DirectorioDtos.TechnicianResponse crearTecnico(
            @Valid @RequestBody DirectorioDtos.TechnicianRequest request) {
        tecnicos.findByEmployeeCode(request.employeeCode()).ifPresent(t -> {
            throw new ProblemException(409, "RESOURCE_NOT_FOUND", "Código duplicado",
                    "Ya existe un técnico con ese código.");
        });
        Tecnico tecnico = new Tecnico();
        tecnico.setEmployeeCode(request.employeeCode());
        tecnico.setFullName(request.fullName());
        tecnico.setZone(request.zone() == null ? "" : request.zone());
        tecnico.setSpecialties(join(request.specialties()));
        tecnico.setAvailable(request.available() == null || request.available());
        tecnicos.save(tecnico);
        return toResponse(tecnico);
    }

    @GetMapping("/technicians/{id}")
    public DirectorioDtos.TechnicianResponse obtenerTecnico(@PathVariable String id) {
        return toResponse(buscarTecnico(id));
    }

    @PatchMapping("/technicians/{id}")
    public DirectorioDtos.TechnicianResponse actualizarTecnico(
            @PathVariable String id, @RequestBody DirectorioDtos.TechnicianPatch request) {
        Tecnico tecnico = buscarTecnico(id);
        if (request.zone() != null) {
            tecnico.setZone(request.zone());
        }
        if (request.specialties() != null) {
            tecnico.setSpecialties(join(request.specialties()));
        }
        if (request.available() != null) {
            tecnico.setAvailable(request.available());
        }
        if (request.active() != null) {
            tecnico.setActive(request.active());
        }
        tecnicos.save(tecnico);
        return toResponse(tecnico);
    }

    @GetMapping("/clients")
    public PageResponse<DirectorioDtos.ClientResponse> listarClientes(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize) {
        List<DirectorioDtos.ClientResponse> todos = clientes.findAll().stream()
                .map(this::toResponse)
                .toList();
        return paginar(todos, page, pageSize);
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    public DirectorioDtos.ClientResponse crearCliente(
            @Valid @RequestBody DirectorioDtos.ClientRequest request) {
        clientes.findByTaxId(request.taxId()).ifPresent(c -> {
            throw new ProblemException(409, "RESOURCE_NOT_FOUND", "Cliente duplicado",
                    "Ya existe un cliente con esa cédula o RUC.");
        });
        Cliente cliente = new Cliente();
        cliente.setName(request.name());
        cliente.setTaxId(request.taxId());
        cliente.setEmail(request.email() == null ? "" : request.email());
        cliente.setPhone(request.phone() == null ? "" : request.phone());
        cliente.setBranchId(request.branchId());
        clientes.save(cliente);
        return toResponse(cliente);
    }

    @GetMapping("/clients/{id}")
    public DirectorioDtos.ClientResponse obtenerCliente(@PathVariable String id) {
        return clientes.findById(id).map(this::toResponse)
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Cliente no encontrado", "No existe el cliente solicitado."));
    }

    @GetMapping("/branches")
    public List<DirectorioDtos.BranchResponse> listarSucursales() {
        return sucursales.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/catalogs/{code}")
    public DirectorioDtos.CatalogResponse obtenerCatalogo(@PathVariable String code) {
        List<CatalogoItem> items = catalogo.findByCatalogCode(code.toUpperCase());
        if (items.isEmpty()) {
            throw new ProblemException(404, "RESOURCE_NOT_FOUND", "Catálogo no encontrado",
                    "No existe el catálogo solicitado.");
        }
        return new DirectorioDtos.CatalogResponse(code.toUpperCase(), code,
                items.stream().map(i -> new DirectorioDtos.CatalogItemResponse(i.getCode(), i.getName(), i.isActive())).toList());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-directorio");
    }

    private Tecnico buscarTecnico(String id) {
        return tecnicos.findById(id)
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Técnico no encontrado", "No existe el técnico solicitado."));
    }

    private DirectorioDtos.TechnicianResponse toResponse(Tecnico t) {
        return new DirectorioDtos.TechnicianResponse(t.getId(), t.getEmployeeCode(), t.getFullName(),
                t.getZone(), split(t.getSpecialties()), t.isAvailable(), t.getOpenTickets(), t.isActive());
    }

    private DirectorioDtos.ClientResponse toResponse(Cliente c) {
        return new DirectorioDtos.ClientResponse(c.getId(), c.getName(), c.getTaxId(), c.getEmail(),
                c.getPhone(), c.getBranchId(), c.isActive());
    }

    private DirectorioDtos.BranchResponse toResponse(Sucursal s) {
        return new DirectorioDtos.BranchResponse(s.getId(), s.getName(), s.getCity(), s.getAddress());
    }

    private static String join(List<String> valores) {
        return valores == null ? "" : String.join(",", valores);
    }

    private static List<String> split(String valor) {
        if (valor == null || valor.isBlank()) {
            return List.of();
        }
        return Arrays.stream(valor.split(",")).filter(s -> !s.isBlank()).toList();
    }

    private static <T> PageResponse<T> paginar(List<T> todos, int page, int pageSize) {
        int p = Math.max(1, page);
        int size = Math.min(100, Math.max(1, pageSize));
        int from = Math.min((p - 1) * size, todos.size());
        int to = Math.min(from + size, todos.size());
        return PageResponse.of(todos.subList(from, to), p, size, todos.size());
    }
}
