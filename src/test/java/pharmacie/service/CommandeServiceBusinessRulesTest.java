package pharmacie.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.ConstraintViolationException;
import pharmacie.dao.LigneRepository;
import pharmacie.dao.MedicamentRepository;

@SpringBootTest
@Transactional
class CommandeServiceBusinessRulesTest {

    private static final int COMMANDE_EN_COURS = 99998;
    private static final int COMMANDE_ENVOYEE = 99999;
    private static final int MEDICAMENT_DISPONIBLE = 98;
    private static final int MEDICAMENT_INDISPONIBLE = 97;

    @Autowired
    private CommandeService service;
    @Autowired
    private LigneRepository ligneRepository;
    @Autowired
    private MedicamentRepository medicamentRepository;

    @Test
    void ajouterLigneCreeUneNouvelleLigneEtIncrementeUnitesCommandees() {
        var ligne = service.ajouterLigne(COMMANDE_EN_COURS, 99, 5);
        assertNotNull(ligne.getId());
        assertEquals(5, ligne.getQuantite());

        var med = medicamentRepository.findById(99).orElseThrow();
        assertEquals(5, med.getUnitesCommandees());
    }

    @Test
    void ajouterLigneAdditionneQuantitesSiLaLigneExisteDeja() {
        var ligne = service.ajouterLigne(COMMANDE_EN_COURS, MEDICAMENT_DISPONIBLE, 3);
        assertEquals(19, ligne.getQuantite());

        var med = medicamentRepository.findById(MEDICAMENT_DISPONIBLE).orElseThrow();
        assertEquals(23, med.getUnitesCommandees());
    }

    @Test
    void ajouterLigneRefuseCommandeEnvoyee() {
        assertThrows(IllegalStateException.class, () ->
            service.ajouterLigne(COMMANDE_ENVOYEE, MEDICAMENT_DISPONIBLE, 1)
        );
    }

    @Test
    void ajouterLigneRefuseMedicamentIndisponible() {
        assertThrows(IllegalStateException.class, () ->
            service.ajouterLigne(COMMANDE_EN_COURS, MEDICAMENT_INDISPONIBLE, 1)
        );
    }

    @Test
    void ajouterLigneRefuseSiStockInsuffisant() {
        assertThrows(IllegalStateException.class, () ->
            service.ajouterLigne(COMMANDE_EN_COURS, MEDICAMENT_DISPONIBLE, 7)
        );
    }

    @Test
    void ajouterLigneRefuseQuantiteNonPositive() {
        assertThrows(ConstraintViolationException.class, () ->
            service.ajouterLigne(COMMANDE_EN_COURS, MEDICAMENT_DISPONIBLE, 0)
        );
    }

    @Test
    void supprimerLigneSupprimeEtDecrementeUnitesCommandees() {
        var ligne = ligneRepository.findByCommandeNumero(COMMANDE_EN_COURS).stream().findFirst().orElseThrow();
        var id = ligne.getId();

        service.supprimerLigne(id);

        assertTrue(ligneRepository.findById(id).isEmpty());
        var med = medicamentRepository.findById(MEDICAMENT_DISPONIBLE).orElseThrow();
        assertEquals(4, med.getUnitesCommandees());
    }

    @Test
    void supprimerLigneRefuseCommandeEnvoyee() {
        var ligneEnvoyee = ligneRepository.findByCommandeNumero(COMMANDE_ENVOYEE).stream().findFirst().orElseThrow();
        assertThrows(IllegalStateException.class, () -> service.supprimerLigne(ligneEnvoyee.getId()));
    }

    @Test
    void enregistreExpeditionMetAJourCommandeEtMedicaments() {
        var commande = service.enregistreExpedition(COMMANDE_EN_COURS);

        assertEquals(LocalDate.now(), commande.getEnvoyeele());
        var med = medicamentRepository.findById(MEDICAMENT_DISPONIBLE).orElseThrow();
        assertEquals(10, med.getUnitesEnStock());
        assertEquals(4, med.getUnitesCommandees());
    }

    @Test
    void enregistreExpeditionRefuseCommandeDejaEnvoyee() {
        assertThrows(IllegalStateException.class, () -> service.enregistreExpedition(COMMANDE_ENVOYEE));
    }

    @Test
    void getCommandeEtCommandesEnCoursFonctionnent() {
        var commande = service.getCommande(COMMANDE_EN_COURS);
        assertEquals(COMMANDE_EN_COURS, commande.getNumero());

        var enCours = service.getCommandeEnCoursPour("2COM");
        assertEquals(COMMANDE_EN_COURS, enCours.getFirst().getNumero());
    }

    @Test
    void getCommandeInexistanteLanceUneException() {
        assertThrows(NoSuchElementException.class, () -> service.getCommande(-1));
    }
}
