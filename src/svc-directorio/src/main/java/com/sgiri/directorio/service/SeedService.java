package com.sgiri.directorio.service;

import com.sgiri.directorio.domain.CatalogoItem;
import com.sgiri.directorio.domain.Cliente;
import com.sgiri.directorio.domain.Sucursal;
import com.sgiri.directorio.domain.Tecnico;
import com.sgiri.directorio.repo.CatalogoItemRepository;
import com.sgiri.directorio.repo.ClienteRepository;
import com.sgiri.directorio.repo.SucursalRepository;
import com.sgiri.directorio.repo.TecnicoRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeedService implements CommandLineRunner {

    private final TecnicoRepository tecnicos;
    private final ClienteRepository clientes;
    private final SucursalRepository sucursales;
    private final CatalogoItemRepository catalogo;

    public SeedService(TecnicoRepository tecnicos, ClienteRepository clientes,
                       SucursalRepository sucursales, CatalogoItemRepository catalogo) {
        this.tecnicos = tecnicos;
        this.clientes = clientes;
        this.sucursales = sucursales;
        this.catalogo = catalogo;
    }

    @Override
    public void run(String... args) {
        if (tecnicos.count() > 0) {
            return;
        }
        Sucursal quevedo = new Sucursal();
        quevedo.setName("Sucursal Quevedo");
        quevedo.setCity("Quevedo");
        quevedo.setAddress("Av. Walter Andrade");
        sucursales.save(quevedo);

        Sucursal buenaFe = new Sucursal();
        buenaFe.setName("Sucursal Buena Fe");
        buenaFe.setCity("Buena Fe");
        buenaFe.setAddress("Calle 7 de Agosto");
        sucursales.save(buenaFe);

        tecnicos.saveAll(List.of(
                tecnico("TEC-001", "Luis Vera", "Quevedo centro", "FIBRA,REDES", true, 2),
                tecnico("TEC-002", "Marta Solís", "Buena Fe", "FIBRA,CLIENTES", true, 1),
                tecnico("TEC-003", "Jorge Paredes", "Valencia", "REDES", false, 4),
                tecnico("TEC-004", "Ana Cedeño", "Babahoyo", "FIBRA", true, 0)));

        clientes.saveAll(List.of(
                cliente("Comercial El Sol", "1204567890001", "compras@elsol.example", "+593981234567", quevedo.getId()),
                cliente("Panadería La Espiga", "1204567890002", "admin@laespiga.example", "+593987654321", quevedo.getId()),
                cliente("Hospital del Sur", "1204567890003", "ti@hospitalsur.example", "+593989998888", buenaFe.getId())));

        catalogo.saveAll(List.of(
                item("CATEGORIA", "FIBRA", "Falla de fibra"),
                item("CATEGORIA", "REDES", "Falla de red"),
                item("PRIORIDAD", "ALTA", "Alta"),
                item("PRIORIDAD", "CRITICA", "Crítica")));
    }

    private static Tecnico tecnico(String codigo, String nombre, String zona, String especialidades,
                                   boolean disponible, int abiertos) {
        Tecnico t = new Tecnico();
        t.setEmployeeCode(codigo);
        t.setFullName(nombre);
        t.setZone(zona);
        t.setSpecialties(especialidades);
        t.setAvailable(disponible);
        t.setOpenTickets(abiertos);
        return t;
    }

    private static Cliente cliente(String nombre, String ruc, String correo, String telefono, String sucursal) {
        Cliente c = new Cliente();
        c.setName(nombre);
        c.setTaxId(ruc);
        c.setEmail(correo);
        c.setPhone(telefono);
        c.setBranchId(sucursal);
        return c;
    }

    private static CatalogoItem item(String catalogo, String codigo, String nombre) {
        CatalogoItem i = new CatalogoItem();
        i.setCatalogCode(catalogo);
        i.setCode(codigo);
        i.setName(nombre);
        return i;
    }
}
