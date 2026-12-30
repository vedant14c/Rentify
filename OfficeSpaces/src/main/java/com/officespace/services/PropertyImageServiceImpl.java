package com.officespace.services;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.officespace.daos.PropertyImageDao;
import com.officespace.entities.PropertyImage;

import jakarta.transaction.Transactional;

@Service
@Transactional
public class PropertyImageServiceImpl {

	@Autowired
	private PropertyImageDao propertyImageDao;

	@Value("${app.upload.dir}")
	private String uploadDir;

	@Autowired private PropertyServiceImpl properties;
    @Autowired private CloudImages cloud;
    @Value("${demo.image-storage:${IMAGE_STORAGE:local}}") private String storage;

    public void uploadImages(Integer propertyId, MultipartFile[] files) {
        properties.requireManager(propertyId);
        if (files == null || files.length > 10) throw new IllegalArgumentException("Select up to ten images");
        try {
            for (MultipartFile file : files) {
                byte[] bytes = file.getBytes();
                String extension = imageType(bytes);
                String url;
                if ("cloudinary".equals(storage)) {
                    url = cloud.upload(bytes, extension);
                } else if ("local".equals(storage)) {
                    String name = java.util.UUID.randomUUID() + "." + extension;
                    Files.write(Files.createDirectories(Paths.get(uploadDir)).resolve(name), bytes);
                    url = "/images/" + name;
                } else throw new IllegalStateException("Unknown image storage provider");
                PropertyImage image = new PropertyImage();
                image.setPropertyId(propertyId);
                image.setImageUrl(url);
                image.setUploadedAt(java.time.LocalDateTime.now());
                propertyImageDao.save(image);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store image", ex);
        }
    }

    static String imageType(byte[] bytes) {
        String header = java.util.HexFormat.of().formatHex(bytes, 0, Math.min(12, bytes.length));
        if (header.startsWith("ffd8ff")) return "jpg";
        if (header.startsWith("89504e470d0a1a0a")) return "png";
        if (header.matches("52494646.{8}57454250")) return "webp";
        throw new IllegalArgumentException("Use a JPEG, PNG or WebP image");
    }

    public List<PropertyImage> getImagesByPropertyId(int propertyId) {
		if (properties.getPropertyById(propertyId) == null) return List.of();
        return propertyImageDao.findByPropertyId(propertyId);
	}

	public String deleteImage(int imageId) {
		PropertyImage image = propertyImageDao.findById(imageId).orElse(null);
		if (image != null) {
            properties.requireManager(image.getPropertyId());
            if (image.getImageUrl() != null && image.getImageUrl().startsWith("https://res.cloudinary.com/"))
                cloud.delete(image.getImageUrl());
			if (image.getImageUrl() != null && image.getImageUrl().startsWith("/images/")) {
				String fileName = image.getImageUrl().substring("/images/".length());
				try {
					Path filePath = Paths.get(uploadDir).resolve(fileName);
					Files.deleteIfExists(filePath);
				} catch (IOException ignored) {}
			}
			propertyImageDao.deleteById(imageId);
		}
		return "Image deleted successfully";
	}
}