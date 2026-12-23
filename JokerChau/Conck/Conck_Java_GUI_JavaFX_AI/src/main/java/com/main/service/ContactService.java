package com.main.service;

import com.main.model.Contact;
import com.main.repository.ContactRepository;

import java.util.ArrayList;
import java.util.List;

public class ContactService {
    private final List<Contact> contacts;
    private final ContactRepository repo;

    public ContactService(ContactRepository repo) {
        this.repo = repo;
        this.contacts = new ArrayList<>(repo.findAll());
    }

    public List<Contact> getContacts() {
        return List.copyOf(contacts);
    }

    public List<Contact> search(String keyword) {
        String k = keyword == null ? "" : keyword.toLowerCase();
        return contacts.stream()
                .filter(c -> searchableText(c).contains(k))
                .toList();
    }

    private static String searchableText(Contact c) {
        return String.join(" ",
                c.name(),
                c.gender(),
                String.join(" ", c.numbers()),
                String.join(" ", c.addresses()),
                String.join(" ", c.emails()),
                String.join(" ", c.tags())).toLowerCase();
    }

    public List<Contact> rearrangeByName() {
        return contacts.stream()
                .sorted(java.util.Comparator
                        .comparing(Contact::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ContactService::firstNumber))
                .toList();
    }

    public List<Contact> rearrangeByNumber() {
        return contacts.stream()
                .sorted(java.util.Comparator
                        .comparing(ContactService::firstNumber)
                        .thenComparing(Contact::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String firstNumber(Contact c) {
        return c.numbers().isEmpty() ? "" : c.numbers().get(0);
    }

    public boolean add(Contact contact) {
        if (contact == null || contact.name().isBlank()) return false;
        if (contacts.contains(contact)) return false;
        contacts.add(contact);
        repo.saveAll(contacts);
        return true;
    }

    /** 批量导入联系人：跳过已存在的完全相同条目，只保存一次。返回新增数量。 */
    public int importContacts(List<Contact> imported) {
        if (imported == null) return 0;
        int added = 0;
        for (Contact c : imported) {
            if (c == null || c.name().isBlank()) continue;
            if (contacts.contains(c)) continue;
            contacts.add(c);
            added++;
        }
        if (added > 0) repo.saveAll(contacts);
        return added;
    }

    public boolean remove(Contact c) {
        if (!contacts.remove(c)) return false;
        repo.saveAll(contacts);
        return true;
    }

    public boolean update(Contact oldContact, Contact newContact) {
        int i = contacts.indexOf(oldContact);
        if (i < 0 || newContact == null || newContact.name().isBlank()) return false;
        contacts.set(i, newContact);
        repo.saveAll(contacts);
        return true;
    }
}
