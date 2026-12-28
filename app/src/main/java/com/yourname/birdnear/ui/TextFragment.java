package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;

import com.yourname.birdnear.R;

/** A page of plain text: the privacy policy, and the credits. */
public class TextFragment extends Fragment {

    public TextFragment() {
        super(R.layout.fragment_text);
    }

    static void open(NavController navController, String title, String text) {
        Bundle arguments = new Bundle();
        arguments.putString("title", title);
        arguments.putString("text", text);
        navController.navigate(R.id.text_page, arguments);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle arguments = requireArguments();
        ((TextView) view.findViewById(R.id.title)).setText(arguments.getString("title"));
        ((TextView) view.findViewById(R.id.text)).setText(arguments.getString("text"));
    }
}
