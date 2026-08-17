package com.homelab.portfoliosync.portfolio.utils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.homelab.portfoliosync.portfolio.model.Security;

public class ReaderUtils {
    public static Security buildSecurityChangingShares(Security securityEntHash, BigDecimal shares) {
        return new Security(securityEntHash.uuid(), securityEntHash.name(), securityEntHash.currency(),
                securityEntHash.isin(), securityEntHash.ticker(), securityEntHash.lastPrice(), shares);
    }

    public static Integer getSecurityIndex(String security) {
        String indexString = security.replace("security", "").replace("[", "").replace("]", "");
        return indexString.isEmpty() ? 0 : Integer.valueOf(indexString) - 1;
    }

    /**
     * Obtiene el nombre del primer nodo hijo
     * 
     * @param parent    Elemento padre
     * @param childName Nombre del hijo
     * @return Nombre del hijo
     */
    public static String getDirectChildText(
            Element parent,
            String childName) {

        NodeList children = parent.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            Node child = children.item(i);

            if (child.getNodeType() == Node.ELEMENT_NODE
                    && childName.equals(child.getNodeName())) {

                return child.getTextContent().trim();
            }
        }

        return null;
    }

    public static Element getDirectChildElement(Element parent, String childName) {
        List<Element> elements = getDirectChildElements(parent, childName);
        return !elements.isEmpty() ? elements.get(0) : null;
    }

    public static List<Element> getDirectChildElements(
            Element parent,
            String childName) {
        List<Element> elements = new ArrayList<>();

        NodeList children = parent.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);

            if (child.getNodeType() == Node.ELEMENT_NODE
                    && childName.equals(child.getNodeName())) {

                elements.add((Element) child);
            }
        }

        return elements;
    }

    public static BigDecimal applyAccountTransactionSign(String type, BigDecimal amount) {
        return switch (type) {
            case "BUY",
                    "REMOVAL",
                    "FEES",
                    "TAXES" ->
                amount.negate();

            default -> amount;
        };
    }

    public static Security resolveSecurity(String reference, List<Security> securities) {
        int position = 1;

        int start = reference.lastIndexOf('[');
        int end = reference.lastIndexOf(']');

        if (start != -1 && end != -1) {
            position = Integer.parseInt(
                    reference.substring(start + 1, end));
        }

        return securities.get(position - 1);
    }
}
