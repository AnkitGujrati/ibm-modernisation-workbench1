package com.workbench.attsnd.support;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/** Reads a message as HR could: with an XML parser that knows nothing of the code under test. */
public record HrMessageReader(String kind, String created, String number, String employee, String date, String type,
        String reason) {

    /** @throws AssertionError if the text is not well-formed XML */
    public static HrMessageReader read(String text) {
        try {
            DocumentBuilder parser = DocumentBuilderFactory.newInstance().newDocumentBuilder();
            parser.setErrorHandler(new DefaultHandler() {
                @Override public void fatalError(SAXParseException e) throws SAXException {
                    throw e;
                }
            });
            Document xml = parser.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
            Element root = xml.getDocumentElement();
            return new HrMessageReader(root.getTagName().replace("Attendance", ""), value(root, "CreationDateTime"),
                    value(root, "BODID"), value(root, "EmployeeID"), value(root, "Date"), value(root, "Type"),
                    value(root, "Reason"));
        } catch (SAXException e) {
            throw new AssertionError("HR cannot read " + text, e);
        } catch (ParserConfigurationException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String value(Element root, String name) {
        if (root.getElementsByTagName(name).getLength() != 1) {
            throw new AssertionError(name + " must be there once");
        }
        return root.getElementsByTagName(name).item(0).getTextContent();
    }

    /** Kind, number, type and reason, for example "Process 0001001-20260414-00001 WFH Work from home". */
    public String brief() {
        return kind + " " + number + " " + type + " " + reason;
    }

    public static List<String> brief(List<String> messages) {
        return messages.stream().map(text -> read(text).brief()).toList();
    }
}
