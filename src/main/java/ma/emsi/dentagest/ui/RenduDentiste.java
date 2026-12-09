package ma.emsi.dentagest.ui;

import java.awt.Component;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;

import ma.emsi.dentagest.model.Dentiste;

/** Affiche un dentiste dans une liste déroulante : « Dr Prénom Nom - spécialité ». */
final class RenduDentiste extends DefaultListCellRenderer {

    private static final long serialVersionUID = 1L;

    static final RenduDentiste INSTANCE = new RenduDentiste();

    @Override
    public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index, boolean selectionne,
                                                  boolean focus) {
        Object texte = valeur instanceof Dentiste dentiste
                ? dentiste.getNomComplet() + (dentiste.getSpecialite() == null ? "" : " - " + dentiste.getSpecialite())
                : valeur;
        return super.getListCellRendererComponent(liste, texte, index, selectionne, focus);
    }
}
