package com.yourname.birdnear.ui;

import android.Manifest;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.view.CameraController;
import androidx.camera.view.LifecycleCameraController;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.yourname.birdnear.R;
import com.yourname.birdnear.databinding.FragmentCameraBinding;

/** Takes a photo of a bird, or picks one from the gallery, and sends it to be identified. */
public class CameraFragment extends Fragment {

    private DetectViewModel viewModel;
    private FragmentCameraBinding binding;
    private LifecycleCameraController camera;

    private final ActivityResultLauncher<String> cameraQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> startCamera());

    /** Android's own picture chooser. The app sees only the chosen picture, with no permission. */
    private final ActivityResultLauncher<PickVisualMediaRequest> gallery =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::picked);

    public CameraFragment() {
        super(R.layout.fragment_camera);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentCameraBinding.bind(view);
        viewModel = new ViewModelProvider(requireActivity()).get(DetectViewModel.class);
        viewModel.findLocation();

        binding.shutterButton.setOnClickListener(button -> takePhoto());
        binding.galleryButton.setOnClickListener(button -> gallery.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        viewModel.getState().observe(getViewLifecycleOwner(), this::show);

        if (hasCameraPermission()) {
            startCamera();
        } else if (savedInstanceState == null) {
            cameraQuestion.launch(Manifest.permission.CAMERA);
        } else {
            startCamera();
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Shows the camera's picture, or says why it can't. The gallery works in both cases. */
    private void startCamera() {
        if (binding == null) {
            return;
        }
        boolean allowed = hasCameraPermission();
        binding.noCamera.setVisibility(allowed ? View.GONE : View.VISIBLE);
        binding.shutterButton.setEnabled(allowed);
        if (allowed && camera == null) {
            camera = new LifecycleCameraController(requireContext());
            camera.setEnabledUseCases(CameraController.IMAGE_CAPTURE);
            camera.bindToLifecycle(getViewLifecycleOwner());
            binding.preview.setController(camera);
        }
    }

    /** The user may come back from the phone's settings, where they allowed the camera. */
    @Override
    public void onResume() {
        super.onResume();
        if (camera == null && hasCameraPermission()) {
            startCamera();
        }
    }

    private void takePhoto() {
        viewModel.findLocation();
        binding.shutterButton.setEnabled(false);
        try {
            camera.takePicture(ContextCompat.getMainExecutor(requireContext()),
                    new ImageCapture.OnImageCapturedCallback() {
                        @Override
                        public void onCaptureSuccess(@NonNull ImageProxy image) {
                            int degrees = image.getImageInfo().getRotationDegrees();
                            android.graphics.Bitmap bitmap = image.toBitmap();
                            image.close();
                            viewModel.identifyPhoto(() -> Photos.turn(bitmap, degrees), true);
                        }

                        @Override
                        public void onError(@NonNull ImageCaptureException problem) {
                            Log.w("CameraFragment", "Could not take a photo", problem);
                            cameraFailed();
                        }
                    });
        } catch (IllegalStateException e) {
            Log.w("CameraFragment", "The camera is not ready", e);
            cameraFailed();
        }
    }

    private void cameraFailed() {
        if (binding != null) {
            binding.shutterButton.setEnabled(true);
            message(R.string.camera_failed);
        }
    }

    private void picked(@Nullable Uri uri) {
        if (uri != null) {
            ContentResolver resolver = requireContext().getApplicationContext().getContentResolver();
            viewModel.identifyPhoto(() -> Photos.read(resolver, uri), false);
        }
    }

    private void show(DetectViewModel.State state) {
        boolean busy = state == DetectViewModel.State.IDENTIFYING;
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.shutterButton.setEnabled(!busy && camera != null);
        binding.galleryButton.setEnabled(!busy);
        switch (state) {
            case FOUND -> {
                viewModel.resultWasShown();
                NavHostFragment.findNavController(this).navigate(R.id.action_camera_to_result);
            }
            case NOTHING_FOUND -> {
                viewModel.resultWasShown();
                message(R.string.nothing_in_photo);
            }
            case FAILED -> {
                viewModel.resultWasShown();
                message(R.string.photo_failed);
            }
            default -> { }
        }
    }

    private void message(int text) {
        Snackbar.make(requireView(), text, Snackbar.LENGTH_LONG)
                .setAnchorView(requireActivity().findViewById(R.id.bottom_bar)).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        camera = null;
    }
}
