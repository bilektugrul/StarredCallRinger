package com.aliarslan.starredcallringer;

import android.Manifest;
import android.app.Notification;
import android.app.Person;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.TextUtils;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

final class StarredContacts {

    private StarredContacts() {
    }

    static boolean isCallerStarred(Context context, Notification notification) {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(CallListenerService.TAG, "No contacts permission");
            return false;
        }
        ContentResolver resolver = context.getContentResolver();
        Bundle extras = notification.extras;
        List<String> names = new ArrayList<>();
        for (Person person : people(extras)) {
            String uri = person.getUri();
            if (!TextUtils.isEmpty(uri) && isUriStarred(resolver, uri)) {
                return true;
            }
            if (!TextUtils.isEmpty(person.getName())) {
                names.add(person.getName().toString());
            }
        }
        String[] legacyPeople = extras.getStringArray(Notification.EXTRA_PEOPLE);
        if (legacyPeople != null) {
            for (String uri : legacyPeople) {
                if (!TextUtils.isEmpty(uri) && isUriStarred(resolver, uri)) {
                    return true;
                }
            }
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        if (!TextUtils.isEmpty(title)) {
            names.add(title.toString());
        }
        for (String name : names) {
            if (isNameStarred(resolver, name)) {
                return true;
            }
        }
        return false;
    }

    private static List<Person> people(Bundle extras) {
        List<Person> people = new ArrayList<>();
        Person callPerson = extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person.class);
        if (callPerson != null) {
            people.add(callPerson);
        }
        ArrayList<Person> list = extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person.class);
        if (list != null) {
            people.addAll(list);
        }
        return people;
    }

    private static boolean isUriStarred(ContentResolver resolver, String uriString) {
        Uri uri = Uri.parse(uriString);
        if ("tel".equals(uri.getScheme())) {
            Uri lookup = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(uri.getSchemeSpecificPart()));
            return anyStarred(resolver, lookup, ContactsContract.PhoneLookup.STARRED, null, null);
        }
        if ("mailto".equals(uri.getScheme())) {
            Uri lookup = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI,
                    Uri.encode(uri.getSchemeSpecificPart()));
            return anyStarred(resolver, lookup, ContactsContract.Contacts.STARRED, null, null);
        }
        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())
                && ContactsContract.AUTHORITY.equals(uri.getAuthority())) {
            return anyStarred(resolver, uri, ContactsContract.Contacts.STARRED, null, null);
        }
        return false;
    }

    private static boolean isNameStarred(ContentResolver resolver, String name) {
        return anyStarred(resolver, ContactsContract.Contacts.CONTENT_URI, ContactsContract.Contacts.STARRED,
                ContactsContract.Contacts.DISPLAY_NAME + " = ? AND " + ContactsContract.Contacts.STARRED + " = 1",
                new String[]{name});
    }

    private static boolean anyStarred(ContentResolver resolver, Uri uri, String starredColumn,
                                      String selection, String[] selectionArgs) {
        try (Cursor cursor = resolver.query(uri, new String[]{starredColumn}, selection, selectionArgs, null)) {
            if (cursor == null) {
                return false;
            }
            while (cursor.moveToNext()) {
                if (cursor.getInt(0) == 1) {
                    return true;
                }
            }
        } catch (Exception e) {
            Log.w(CallListenerService.TAG, "Contact lookup failed for " + uri, e);
        }
        return false;
    }
}
