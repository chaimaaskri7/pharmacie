package pharmacie.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Positive;
import lombok.extern.slf4j.Slf4j;
import pharmacie.dao.CommandeRepository;
import pharmacie.dao.DispensaireRepository;
import pharmacie.dao.LigneRepository;
import pharmacie.dao.MedicamentRepository;
import pharmacie.entity.Commande;
import pharmacie.entity.Ligne;

@Slf4j
@Service
@Validated
public class CommandeService {
    private final CommandeRepository commandeDao;
    private final DispensaireRepository dispensaireDao;
    private final LigneRepository ligneDao;
    private final MedicamentRepository medicamentDao;

    public CommandeService(
        CommandeRepository commandeDao,
        DispensaireRepository dispensaireDao,
        LigneRepository ligneDao,
        MedicamentRepository medicamentDao
    ) {
        this.commandeDao = commandeDao;
        this.dispensaireDao = dispensaireDao;
        this.ligneDao = ligneDao;
        this.medicamentDao = medicamentDao;
    }

    @Transactional
    public Commande creerCommande(@NonNull String dispensaireCode) {
        log.info("Service : Creation d'une commande pour {}", dispensaireCode);
        var dispensaire = dispensaireDao.findById(dispensaireCode).orElseThrow();
        var nouvelleCommande = new Commande(dispensaire);
        nouvelleCommande.setAdresseLivraison(dispensaire.getAdresse());
        var nbArticles = dispensaireDao.nombreArticlesCommandesPar(dispensaireCode);
        if (nbArticles > 100) {
            nouvelleCommande.setRemise(new BigDecimal("0.15"));
        }
        commandeDao.save(nouvelleCommande);
        return nouvelleCommande;
    }

    @Transactional
    public Ligne ajouterLigne(int commandeNum, int medicamentRef, @Positive int quantite) {
        var commande = commandeDao.findById(commandeNum).orElseThrow();
        if (commande.getEnvoyeele() != null) {
            throw new IllegalStateException("La commande est deja envoyee");
        }

        var medicament = medicamentDao.findById(medicamentRef).orElseThrow();
        if (medicament.isIndisponible()) {
            throw new IllegalStateException("Le medicament est indisponible");
        }

        int totalCommande = medicament.getUnitesCommandees() + quantite;
        if (totalCommande > medicament.getUnitesEnStock()) {
            throw new IllegalStateException("Stock insuffisant");
        }

        var ligne = ligneDao.findByCommandeAndMedicament(commande, medicament).orElseGet(() -> {
            var nouvelleLigne = new Ligne(commande, medicament, quantite);
            commande.getLignes().add(nouvelleLigne);
            return nouvelleLigne;
        });
        if (ligne.getId() != null) {
            ligne.setQuantite(ligne.getQuantite() + quantite);
        }

        medicament.setUnitesCommandees(totalCommande);
        medicamentDao.save(medicament);
        return ligneDao.save(ligne);
    }

    @Transactional
    public void supprimerLigne(int id) {
        var ligne = ligneDao.findById(id).orElseThrow();
        if (ligne.getCommande().getEnvoyeele() != null) {
            throw new IllegalStateException("La commande est deja envoyee");
        }

        var medicament = ligne.getMedicament();
        medicament.setUnitesCommandees(medicament.getUnitesCommandees() - ligne.getQuantite());
        medicamentDao.save(medicament);
        ligneDao.delete(ligne);
    }

    @Transactional
    public Commande enregistreExpedition(int commandeNum) {
        var commande = commandeDao.findById(commandeNum).orElseThrow();
        if (commande.getEnvoyeele() != null) {
            throw new IllegalStateException("La commande est deja envoyee");
        }

        commande.setEnvoyeele(LocalDate.now());
        for (var ligne : commande.getLignes()) {
            var medicament = ligne.getMedicament();
            var quantite = ligne.getQuantite();
            medicament.setUnitesEnStock(medicament.getUnitesEnStock() - quantite);
            medicament.setUnitesCommandees(medicament.getUnitesCommandees() - quantite);
            medicamentDao.save(medicament);
        }
        return commandeDao.save(commande);
    }

    @Transactional
    public Commande getCommande(int commandeNum) {
        return commandeDao.findById(commandeNum).orElseThrow();
    }

    @Transactional
    public List<Commande> getCommandeEnCoursPour(String dispensaireCode) {
        return commandeDao.commandesEnCoursPour(dispensaireCode);
    }
}
