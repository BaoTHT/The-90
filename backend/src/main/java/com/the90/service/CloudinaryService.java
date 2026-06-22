package com.the90.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Map;

@Service
@Slf4j
public class CloudinaryService {

    private Cloudinary cloudinary;

    public CloudinaryService(@Value("${cloudinary.url}") String cloudinaryUrl) {
        try {
            if (cloudinaryUrl != null && !cloudinaryUrl.startsWith("cloudinary://...")) {
                this.cloudinary = new Cloudinary(cloudinaryUrl);
                log.info("Cloudinary successfully initialized.");
            } else {
                log.warn("Cloudinary URL is not configured or uses default template. Image uploads will fallback to dummy links.");
            }
        } catch (Exception e) {
            log.error("Failed to initialize Cloudinary client", e);
        }
    }

    public String uploadImage(MultipartFile file) {
        if (cloudinary == null) {
            log.warn("Cloudinary not configured. Returning static mock image URL.");
            return "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=500&auto=format&fit=crop&q=60";
        }

        try {
            Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.emptyMap());
            return uploadResult.get("secure_url").toString();
        } catch (IOException e) {
            log.error("Failed to upload image to Cloudinary", e);
            throw new RuntimeException("Image upload failed", e);
        }
    }
}
