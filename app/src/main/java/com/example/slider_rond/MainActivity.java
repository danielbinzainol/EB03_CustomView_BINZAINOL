package com.example.slider_rond; // Assurez-vous que c'est votre package réel

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;

// Importation de votre CustomView et de son interface
import com.example.slider_rond.CircularSliderView;

public class MainActivity extends AppCompatActivity {

    private CircularSliderView mCircularSlider;
    private TextView mValueDisplay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Logique pour gérer la zone sécurisée de l'écran (barres système)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 1. Récupération des vues
        mCircularSlider = findViewById(R.id.circular_slider);
        mValueDisplay = findViewById(R.id.value_display_text);

        // 2. Initialisation de l'affichage
        updateDisplay(mCircularSlider.getValue());

        // 3. Mise en place de l'écouteur de changement de valeur (communication CustomView -> Activity)
        mCircularSlider.setOnValueChangeListener(new CircularSliderView.OnValueChangeListener() {
            @Override
            public void onValueChanged(float value) {
                updateDisplay(value); // Mis à jour à chaque glissement/double clic
            }
        });
    }

    /**
     * Met à jour le TextView avec la nouvelle valeur du slider.
     */
    private void updateDisplay(float value) {
        String text = String.format("Valeur : %.0f%%", value);
        mValueDisplay.setText(text);
    }

}

