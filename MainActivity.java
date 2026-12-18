package com.aruljayam.meterauto.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import com.google.firebase.storage.*;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String ADMIN_UID =
            "SET_VERIFIED_ADMIN_UID";

    private static final int PHOTO = 1001;
    private static final int LICENCE = 1002;
    private static final int RC_BOOK = 1003;
    private static final int INSURANCE = 1004;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseStorage storage;

    private LinearLayout root;

    private EditText nameInput;
    private EditText phoneInput;
    private EditText vehicleInput;
    private EditText licenceInput;
    private EditText rcInput;
    private EditText insuranceInput;

    private Button saveButton;

    private Uri photoUri;

    private final Map<String, Uri> documents =
            new HashMap<>();

    private String editingId = null;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (isAdmin(user)) {
            dashboard();
        } else {
            if (user != null) auth.signOut();
            loginScreen();
        }
    }

    private boolean isAdmin(FirebaseUser user) {
        return user != null
                && !"SET_VERIFIED_ADMIN_UID".equals(ADMIN_UID)
                && ADMIN_UID.equals(user.getUid());
    }

    private boolean checkAdmin() {
        if (isAdmin(auth.getCurrentUser())) {
            return true;
        }

        auth.signOut();
        loginScreen();
        toast("ADMIN ACCESS DENIED");
        return false;
    }

    private void screen(String title) {
        ScrollView scroll = new ScrollView(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(30, 35, 30, 30);

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(23);

        root.addView(heading);
        scroll.addView(root);
        setContentView(scroll);
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        root.addView(e);
        return e;
    }

    private Button button(
            String title,
            Runnable action
    ) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(v -> action.run());
        root.addView(b);
        return b;
    }

    private void toast(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private String value(EditText e) {
        return e.getText().toString().trim();
    }

    private String docText(
            DocumentSnapshot doc,
            String key
    ) {
        String result = doc.getString(key);
        return result == null ? "" : result;
    }

    // ADMIN LOGIN

    private void loginScreen() {
        screen("ARUL JAYAM ADMIN LOGIN");

        EditText email = input("Admin Email");
        email.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );

        EditText password = input("Password");
        password.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        );

        TextView status = new TextView(this);
        root.addView(status);

        Button login = button("LOGIN", () -> {});

        login.setOnClickListener(v -> {
            String e = value(email);
            String p = password.getText().toString();

            if (e.isEmpty() || p.isEmpty()) {
                status.setText(
                        "Enter Email and Password"
                );
                return;
            }

            login.setEnabled(false);
            status.setText("Checking Login...");

            auth.signInWithEmailAndPassword(e, p)
                    .addOnCompleteListener(this, task -> {

                        login.setEnabled(true);

                        if (!task.isSuccessful()) {
                            status.setText("LOGIN FAILED");
                            return;
                        }

                        if (!isAdmin(auth.getCurrentUser())) {
                            auth.signOut();
                            status.setText(
                                    "ADMIN ACCESS DENIED"
                            );
                            return;
                        }

                        dashboard();
                    });
        });
    }

    // ADMIN DASHBOARD

    private void dashboard() {
        if (!checkAdmin()) return;

        screen("ARUL JAYAM ADMIN DASHBOARD");

        button(
                "REGISTER DRIVER",
                () -> driverForm(null)
        );

        button(
                "DRIVER LIST / EDIT / APPROVE / BLOCK",
                this::driverList
        );

        button(
                "RATE SETTINGS",
                this::rateSettings
        );

        button("LOGOUT", () -> {
            auth.signOut();
            loginScreen();
        });
    }

    // DRIVER REGISTRATION AND EDIT

    private void driverForm(DocumentSnapshot existing) {
        if (!checkAdmin()) return;

        editingId = existing == null
                ? null
                : existing.getId();

        photoUri = null;
        documents.clear();

        screen(existing == null
                ? "DRIVER REGISTRATION"
                : "EDIT DRIVER");

        nameInput = input("Driver Name");
        phoneInput = input("Mobile Number");
        vehicleInput = input("Vehicle Number");

        licenceInput = input("Driving Licence Number");
        rcInput = input("RC Book Number");
        insuranceInput = input("Insurance Details");

        phoneInput.setInputType(
                InputType.TYPE_CLASS_PHONE
        );

        if (existing != null) {
            nameInput.setText(
                    docText(existing, "name")
            );

            phoneInput.setText(
                    existing.getId().replaceFirst(
                            "^\\+91", ""
                    )
            );

            phoneInput.setEnabled(false);

            vehicleInput.setText(
                    docText(existing, "vehicleNumber")
            );

            licenceInput.setText(
                    docText(existing, "licence")
            );

            rcInput.setText(
                    docText(existing, "rcBook")
            );

            insuranceInput.setText(
                    docText(existing, "insurance")
            );
        }

        button(
                "UPLOAD DRIVER PHOTO",
                () -> chooseFile(PHOTO)
        );

        button(
                "UPLOAD DRIVING LICENCE",
                () -> chooseFile(LICENCE)
        );

        button(
                "UPLOAD RC BOOK",
                () -> chooseFile(RC_BOOK)
        );

        button(
                "UPLOAD INSURANCE",
                () -> chooseFile(INSURANCE)
        );

        if (existing != null) {
            viewDocument(
                    existing,
                    "licenceDocumentPath",
                    "LICENCE"
            );

            viewDocument(
                    existing,
                    "rcDocumentPath",
                    "RC BOOK"
            );

            viewDocument(
                    existing,
                    "insuranceDocumentPath",
                    "INSURANCE"
            );
        }

        saveButton = button(
                "SAVE DRIVER",
                this::saveDriver
        );

        button("BACK", this::dashboard);
    }

    // DOCUMENT PICKER

    private void chooseFile(int requestCode) {
        Intent intent = new Intent(
                Intent.ACTION_OPEN_DOCUMENT
        );

        intent.addCategory(
                Intent.CATEGORY_OPENABLE
        );

        if (requestCode == PHOTO) {
            intent.setType("image/*");
        } else {
            intent.setType("*/*");

            intent.putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    new String[]{
                            "application/pdf",
                            "image/jpeg",
                            "image/png",
                            "image/webp"
                    }
            );
        }

        startActivityForResult(
                intent,
                requestCode
        );
    }

    private String documentKey(int requestCode) {
        switch (requestCode) {
            case LICENCE:
                return "licenceDocumentPath";

            case RC_BOOK:
                return "rcDocumentPath";

            case INSURANCE:
                return "insuranceDocumentPath";

            default:
                return null;
        }
    }

    private String validMime(
            Uri uri,
            boolean photo
    ) {
        if (uri == null) return null;

        String mime =
                getContentResolver().getType(uri);

        if ("image/jpeg".equals(mime)
                || "image/png".equals(mime)
                || "image/webp".equals(mime)) {
            return mime;
        }

        if (!photo
                && "application/pdf".equals(mime)) {
            return mime;
        }

        return null;
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (resultCode != RESULT_OK
                || data == null) {
            return;
        }

        Uri uri = data.getData();

        String key = documentKey(requestCode);

        if (requestCode != PHOTO && key == null) {
            return;
        }

        if (validMime(
                uri,
                requestCode == PHOTO
        ) == null) {
            toast("INVALID FILE TYPE");
            return;
        }

        if (requestCode == PHOTO) {
            photoUri = uri;
        } else {
            documents.put(key, uri);
        }

        toast("FILE SELECTED");
    }

    // SAVE DRIVER

    private void saveDriver() {
        if (!checkAdmin()) return;

        String name = value(nameInput);
        String mobile = value(phoneInput);
        String vehicle = value(vehicleInput);

        if (name.isEmpty()
                || vehicle.isEmpty()
                || !mobile.matches("[6-9][0-9]{9}")) {
            toast("CHECK DRIVER DETAILS");
            return;
        }

        String id = "+91" + mobile;

        if (editingId != null
                && !editingId.equals(id)) {
            toast("MOBILE CHANGE NEEDS MIGRATION");
            return;
        }

        Map<String, Object> driver =
                new HashMap<>();

        driver.put("name", name);
        driver.put("mobile", id);
        driver.put("vehicleNumber", vehicle);

        driver.put(
                "licence",
                value(licenceInput)
        );

        driver.put(
                "rcBook",
                value(rcInput)
        );

        driver.put(
                "insurance",
                value(insuranceInput)
        );

        driver.put(
                "updatedAt",
                FieldValue.serverTimestamp()
        );

        DocumentReference ref =
                db.collection("drivers").document(id);

        saveButton.setEnabled(false);

        if (editingId == null) {
            driver.put("approved", false);
            driver.put("status", "pending");

            driver.put(
                    "createdAt",
                    FieldValue.serverTimestamp()
            );

            db.runTransaction(transaction -> {
                DocumentSnapshot old =
                        transaction.get(ref);

                if (old.exists()) {
                    throw new IllegalStateException(
                            "DRIVER ALREADY EXISTS"
                    );
                }

                transaction.set(ref, driver);
                return null;

            }).addOnSuccessListener(v ->
                    afterDriverSave(ref)
            ).addOnFailureListener(e -> {
                saveButton.setEnabled(true);
                toast("REGISTRATION FAILED");
            });

        } else {
            ref.update(driver)
                    .addOnSuccessListener(v ->
                            afterDriverSave(ref)
                    )
                    .addOnFailureListener(e -> {
                        saveButton.setEnabled(true);
                        toast("UPDATE FAILED");
                    });
        }
    }

    private void afterDriverSave(
            DocumentReference ref
    ) {
        if (photoUri != null) {
            uploadPhoto(ref);
        } else {
            uploadNextDocument(ref);
        }
    }

    // DRIVER PHOTO UPLOAD

    private void uploadPhoto(
            DocumentReference ref
    ) {
        if (!checkAdmin()) return;

        String mime = validMime(
                photoUri,
                true
        );

        if (mime == null) {
            saveButton.setEnabled(true);
            toast("INVALID PHOTO");
            return;
        }

        String path =
                "driver_photos/" +
                ref.getId() + "/" +
                System.currentTimeMillis();

        StorageReference file =
                storage.getReference().child(path);

        StorageMetadata metadata =
                new StorageMetadata.Builder()
                        .setContentType(mime)
                        .build();

        file.putFile(photoUri, metadata)
                .addOnSuccessListener(task ->
                        file.getDownloadUrl()
                                .addOnSuccessListener(url ->
                                        ref.update(
                                                "photoUrl",
                                                url.toString()
                                        ).addOnSuccessListener(v ->
                                                uploadNextDocument(ref)
                                        ).addOnFailureListener(e -> {
                                            saveButton.setEnabled(true);
                                            toast("PHOTO URL SAVE FAILED");
                                        })
                                )
                                .addOnFailureListener(e -> {
                                    saveButton.setEnabled(true);
                                    toast("PHOTO URL FAILED");
                                })
                )
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("PHOTO UPLOAD FAILED");
                });
    }

    // LICENCE / RC / INSURANCE UPLOAD

    private void uploadNextDocument(
            DocumentReference ref
    ) {
        if (!checkAdmin()) return;

        if (documents.isEmpty()) {
            toast("DRIVER DETAILS SAVED");
            dashboard();
            return;
        }

        String key =
                documents.keySet().iterator().next();

        Uri uri = documents.remove(key);

        String mime = validMime(uri, false);

        if (mime == null) {
            saveButton.setEnabled(true);
            toast("INVALID DOCUMENT");
            return;
        }

        String extension;

        if ("application/pdf".equals(mime)) {
            extension = ".pdf";
        } else if ("image/png".equals(mime)) {
            extension = ".png";
        } else if ("image/webp".equals(mime)) {
            extension = ".webp";
        } else {
            extension = ".jpg";
        }

        String path =
                "driver_documents/" +
                ref.getId() + "/" +
                key + "_" +
                System.currentTimeMillis() +
                extension;

        StorageReference file =
                storage.getReference().child(path);

        StorageMetadata metadata =
                new StorageMetadata.Builder()
                        .setContentType(mime)
                        .build();

        file.putFile(uri, metadata)
                .addOnSuccessListener(task ->
                        ref.update(
                                key,
                                path,
                                "updatedAt",
                                FieldValue.serverTimestamp()
                        ).addOnSuccessListener(v ->
                                uploadNextDocument(ref)
                        ).addOnFailureListener(e -> {
                            saveButton.setEnabled(true);
                            toast("DOCUMENT SAVE FAILED");
                        })
                )
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("DOCUMENT UPLOAD FAILED");
                });
    }

    // VIEW DRIVER DOCUMENTS

    private void viewDocument(
            DocumentSnapshot doc,
            String key,
            String label
    ) {
        String path = docText(doc, key);

        if (path.isEmpty()) return;

        button("VIEW " + label, () -> {
            if (!checkAdmin()) return;

            storage.getReference()
                    .child(path)
                    .getDownloadUrl()
                    .addOnSuccessListener(url -> {
                        Intent intent = new Intent(
                                Intent.ACTION_VIEW,
                                url
                        );

                        try {
                            startActivity(intent);
                        } catch (Exception e) {
                            toast("DOCUMENT VIEW FAILED");
                        }
                    })
                    .addOnFailureListener(e ->
                            toast("DOCUMENT ACCESS FAILED")
                    );
        });
    }

    // DRIVER LIST

    private void driverList() {
        if (!checkAdmin()) return;

        screen("DRIVER LIST");

        button("BACK", this::dashboard);

        db.collection("drivers")
                .get(Source.SERVER)
                .addOnSuccessListener(result -> {

                    for (DocumentSnapshot doc :
                            result.getDocuments()) {

                        TextView row =
                                new TextView(this);

                        row.setText(
                                docText(doc, "name") +
                                "\n" + doc.getId() +
                                "\n" + docText(doc, "status")
                        );

                        row.setTextSize(17);
                        root.addView(row);

                        button(
                                "EDIT " + doc.getId(),
                                () -> driverForm(doc)
                        );

                        button(
                                "APPROVE",
                                () -> changeStatus(doc, true)
                        );

                        button(
                                "BLOCK",
                                () -> changeStatus(doc, false)
                        );

                        button(
                                "REMOVE",
                                () -> removeDriver(doc)
                        );
                    }
                })
                .addOnFailureListener(e ->
                        toast("DRIVER LIST FAILED")
                );
    }

    // APPROVE / BLOCK

    private void changeStatus(
            DocumentSnapshot doc,
            boolean approved
    ) {
        if (!checkAdmin()) return;

        Map<String, Object> update =
                new HashMap<>();

        update.put("approved", approved);

        update.put(
                "status",
                approved ? "active" : "blocked"
        );

        update.put(
                "updatedAt",
                FieldValue.serverTimestamp()
        );

        doc.getReference()
                .update(update)
                .addOnSuccessListener(v -> {
                    toast("STATUS UPDATED");
                    driverList();
                })
                .addOnFailureListener(e ->
                        toast("STATUS UPDATE FAILED")
                );
    }

    // REMOVE DRIVER

    private void removeDriver(
            DocumentSnapshot doc
    ) {
        if (!checkAdmin()) return;

        new AlertDialog.Builder(this)
                .setTitle("REMOVE DRIVER?")
                .setMessage(
                        doc.getId() +
                        "\nDriver record will be removed."
                )
                .setNegativeButton(
                        "CANCEL",
                        null
                )
                .setPositiveButton(
                        "REMOVE",
                        (dialog, which) -> {

                            if (!checkAdmin()) return;

                            doc.getReference()
                                    .delete()
                                    .addOnSuccessListener(v -> {
                                        toast("DRIVER REMOVED");
                                        driverList();
                                    })
                                    .addOnFailureListener(e ->
                                            toast("REMOVE FAILED")
                                    );
                        }
                )
                .show();
    }

    // RATE SETTINGS

    private void rateSettings() {
        if (!checkAdmin()) return;

        screen("ADMIN RATE SETTINGS");

        final String[] keys = {
                "dayBase",
                "dayPerKm",
                "nightBase",
                "nightPerKm",
                "dayWaiting",
                "nightWaiting"
        };

        final EditText[] fields =
                new EditText[keys.length];

        for (int i = 0; i < keys.length; i++) {
            fields[i] = input(keys[i]);

            fields[i].setInputType(
                    InputType.TYPE_CLASS_NUMBER |
                    InputType.TYPE_NUMBER_FLAG_DECIMAL
            );
        }

        Button save = button(
                "SAVE RATES",
                () -> {}
        );

        save.setEnabled(false);

        button("BACK", this::dashboard);

        DocumentReference rates =
                db.collection("settings")
                        .document("rates");

        rates.get(Source.SERVER)
                .addOnSuccessListener(doc -> {

                    for (int i = 0;
                         i < keys.length;
                         i++) {

                        Object n = doc.get(keys[i]);

                        if (n != null) {
                            fields[i].setText(
                                    n.toString()
                            );
                        }
                    }

                    save.setEnabled(true);
                })
                .addOnFailureListener(e ->
                        toast("RATE LOAD FAILED")
                );

        save.setOnClickListener(v -> {
            if (!checkAdmin()) return;

            Map<String, Object> values =
                    new HashMap<>();

            try {
                for (int i = 0;
                     i < keys.length;
                     i++) {

                    double n = Double.parseDouble(
                            value(fields[i])
                    );

                    if (Double.isNaN(n)
                            || Double.isInfinite(n)
                            || n < 0
                            || n > 100000) {
                        throw new NumberFormatException();
                    }

                    values.put(keys[i], n);
                }

            } catch (NumberFormatException e) {
                toast("INVALID RATE");
                return;
            }

            values.put(
                    "updatedAt",
                    FieldValue.serverTimestamp()
            );

            save.setEnabled(false);

            rates.set(
                    values,
                    SetOptions.merge()
            ).addOnSuccessListener(result -> {
                toast("RATES SAVED");
                save.setEnabled(true);
            }).addOnFailureListener(e -> {
                toast("RATE SAVE FAILED");
                save.setEnabled(true);
            });
        });
    }
}
