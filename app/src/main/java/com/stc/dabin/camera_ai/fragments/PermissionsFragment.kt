package com.stc.dabin.camera_ai.fragments

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.navigation.Navigation
import androidx.navigation.fragment.findNavController
import com.stc.dabin.camera_ai.R

private val PERMISSIONS_REQUIRED = arrayOf(Manifest.permission.CAMERA,Manifest.permission.ACCESS_FINE_LOCATION)

class PermissionsFragment: Fragment() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permissionsLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ){results ->
            val allGranted = results.values.all { it }
            if (allGranted) {
                navigateToCamera_activityLevel()
            } else {
                Toast.makeText(context, "Permissions denied", Toast.LENGTH_SHORT).show()
            }
        }

        if (hasPermissions(requireContext())) {
            navigateToCamera_activityLevel()
        } else {
            permissionsLauncher.launch(PERMISSIONS_REQUIRED)
        }
    }

    /*
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val permissionsLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ){results ->
            val allGranted = results.values.all { it }
            if (allGranted) {
                navigateToCamera()
            } else {
                Toast.makeText(context, "Permissions denied", Toast.LENGTH_SHORT).show()
            }
        }

        if (hasPermissions(requireContext())) {
            navigateToCamera()
        } else {
            permissionsLauncher.launch(PERMISSIONS_REQUIRED)
        }
    }
*/

    private fun navigateToCamera() {
        viewLifecycleOwner.lifecycleScope.launch {
            findNavController().navigate(PermissionsFragmentDirections.actionPermissionsToCamera())
        }
    }

    private fun navigateToCamera_activityLevel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Navigation.findNavController(requireActivity(), R.id.fragment_container)
                    .navigate(PermissionsFragmentDirections.actionPermissionsToCamera())
            }
        }
    }




    companion object {
        fun hasPermissions(context: Context) =
            PERMISSIONS_REQUIRED.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }





}