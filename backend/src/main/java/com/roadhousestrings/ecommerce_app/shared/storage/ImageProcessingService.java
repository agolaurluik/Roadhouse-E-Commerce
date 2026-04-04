package com.roadhousestrings.ecommerce_app.shared.storage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import net.coobird.thumbnailator.Thumbnails;

@Service
public class ImageProcessingService {

    private final Path uploadPath;
    
    // Image size configurations
    private static final int THUMBNAIL_WIDTH = 200;
    private static final int THUMBNAIL_HEIGHT = 200;
    
    private static final int MEDIUM_WIDTH = 500;
    private static final int MEDIUM_HEIGHT = 500;
    
    private static final int LARGE_WIDTH = 1200;
    private static final int LARGE_HEIGHT = 1200;

    public ImageProcessingService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadPath);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory", e);
        }
    }

    /**
     * Store an image and create multiple sizes (thumbnail, medium, large)
     * Returns a map with the base filename and paths for each size
     */
    public Map<String, String> storeImageWithSizes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        // Validate it's an image
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new IllegalArgumentException("File must be an image");
        }

        String original = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "file"));
        String ext = StringUtils.getFilenameExtension(original);
        
        // Default to jpg if no extension
        if (ext == null || ext.isBlank()) {
            ext = "jpg";
        }
        
        // Normalize extension to lowercase
        ext = ext.toLowerCase();
        
        // Only support common image formats
        if (!ext.matches("jpg|jpeg|png|gif|webp")) {
            ext = "jpg";
        }

        String baseFilename = UUID.randomUUID().toString();
        
        Map<String, String> filenames = new HashMap<>();
        
        try {
            // Read the original image
            BufferedImage originalImage = ImageIO.read(file.getInputStream());
            if (originalImage == null) {
                throw new IOException("Could not read image file");
            }

            // Store original/large size
            String largeFilename = baseFilename + "_large." + ext;
            Path largePath = uploadPath.resolve(largeFilename);
            createResizedImage(originalImage, largePath, LARGE_WIDTH, LARGE_HEIGHT, ext);
            filenames.put("large", largeFilename);

            // Create and store medium size
            String mediumFilename = baseFilename + "_medium." + ext;
            Path mediumPath = uploadPath.resolve(mediumFilename);
            createResizedImage(originalImage, mediumPath, MEDIUM_WIDTH, MEDIUM_HEIGHT, ext);
            filenames.put("medium", mediumFilename);

            // Create and store thumbnail
            String thumbnailFilename = baseFilename + "_thumb." + ext;
            Path thumbnailPath = uploadPath.resolve(thumbnailFilename);
            createResizedImage(originalImage, thumbnailPath, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, ext);
            filenames.put("thumbnail", thumbnailFilename);

            // Set base filename (without size suffix)
            filenames.put("base", baseFilename);
            
        } catch (IOException e) {
            throw new RuntimeException("Failed to process and store image", e);
        }

        return filenames;
    }

    /**
     * Create a resized version of the image
     */
    private void createResizedImage(BufferedImage original, Path targetPath, int maxWidth, int maxHeight, String format) throws IOException {
        // Use Thumbnails to resize while maintaining aspect ratio
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        
        Thumbnails.of(original)
            .size(maxWidth, maxHeight)
            .outputFormat(format)
            .toOutputStream(outputStream);
        
        // Write to file
        Files.copy(
            new ByteArrayInputStream(outputStream.toByteArray()),
            targetPath,
            StandardCopyOption.REPLACE_EXISTING
        );
    }

    /**
     * Process an existing image file from disk and create multiple sizes
     * Used for seeding static images
     * Returns the base filename (UUID)
     */
    public String processAndStoreSeededImage(String sourceImageFilename) {
        Path sourcePath = uploadPath.resolve(sourceImageFilename);
        
        if (!Files.exists(sourcePath)) {
            throw new RuntimeException("Source image file not found: " + sourceImageFilename);
        }

        String ext = StringUtils.getFilenameExtension(sourceImageFilename);
        if (ext == null || ext.isBlank()) {
            ext = "jpg";
        }
        ext = ext.toLowerCase();
        
        if (!ext.matches("jpg|jpeg|png|gif|webp")) {
            ext = "jpg";
        }

        String baseFilename = UUID.randomUUID().toString();
        
        try {
            // Read the source image
            BufferedImage originalImage = ImageIO.read(sourcePath.toFile());
            if (originalImage == null) {
                throw new IOException("Could not read image file: " + sourceImageFilename);
            }

            // Create and store large size
            String largeFilename = baseFilename + "_large." + ext;
            Path largePath = uploadPath.resolve(largeFilename);
            createResizedImage(originalImage, largePath, LARGE_WIDTH, LARGE_HEIGHT, ext);

            // Create and store medium size
            String mediumFilename = baseFilename + "_medium." + ext;
            Path mediumPath = uploadPath.resolve(mediumFilename);
            createResizedImage(originalImage, mediumPath, MEDIUM_WIDTH, MEDIUM_HEIGHT, ext);

            // Create and store thumbnail
            String thumbnailFilename = baseFilename + "_thumb." + ext;
            Path thumbnailPath = uploadPath.resolve(thumbnailFilename);
            createResizedImage(originalImage, thumbnailPath, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, ext);
            
            System.out.println("Processed seed image: " + sourceImageFilename + " -> " + baseFilename);
            return baseFilename;
            
        } catch (IOException e) {
            throw new RuntimeException("Failed to process seed image: " + sourceImageFilename, e);
        }
    }

    /**
     * Delete all variants of an image
     */
    public void deleteImage(String baseFilename) {
        if (baseFilename == null || baseFilename.isBlank()) {
            return;
        }

        try {
            // Try to delete all possible variants
            String[] sizes = {"_large", "_medium", "_thumb"};
            String[] extensions = {"jpg", "jpeg", "png", "gif", "webp"};
            
            for (String size : sizes) {
                for (String ext : extensions) {
                    Path file = uploadPath.resolve(baseFilename + size + "." + ext);
                    Files.deleteIfExists(file);
                }
            }
        } catch (IOException e) {
            // Log but don't throw - file deletion is not critical
            System.err.println("Failed to delete image variants: " + e.getMessage());
        }
    }

    public Path getUploadPath() {
        return uploadPath;
    }
}
