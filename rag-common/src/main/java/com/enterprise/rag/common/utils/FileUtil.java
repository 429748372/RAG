package com.enterprise.rag.common.utils;

import com.enterprise.rag.common.constant.CommonConstants;
import com.enterprise.rag.framework.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 文件工具类
 */
@Slf4j
public class FileUtil {

    private FileUtil() {}

    public static String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf('.') == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }

    public static boolean isSupportedFileType(String filename) {
        String ext = getFileExtension(filename);
        for (String supported : CommonConstants.SUPPORTED_FILE_TYPES) {
            if (supported.equals(ext)) {
                return true;
            }
        }
        return false;
    }

    public static String generateUniqueFilename(String originalFilename) {
        String ext = getFileExtension(originalFilename);
        return UUID.randomUUID().toString().replace("-", "") + "." + ext;
    }

    public static String saveFile(MultipartFile file, String uploadDir) {
        if (!isSupportedFileType(file.getOriginalFilename())) {
            throw new BusinessException(1008, "不支持的文件类型");
        }
        try {
            // 转换为绝对路径并确保目录存在
            Path dirPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            if (!Files.exists(dirPath)) {
                Files.createDirectories(dirPath);
            }
            String newFilename = generateUniqueFilename(file.getOriginalFilename());
            Path filePath = dirPath.resolve(newFilename);
            // 使用流式写入，避免 transferTo 的相对路径问题
            try (var inputStream = file.getInputStream()) {
                Files.copy(inputStream, filePath);
            }
            return filePath.toString();
        } catch (IOException e) {
            log.error("文件保存失败: {}", e.getMessage(), e);
            throw new BusinessException(1007, "文件上传失败");
        }
    }

    public static long getFileSize(String filePath) {
        try {
            return Files.size(Paths.get(filePath));
        } catch (IOException e) {
            return 0;
        }
    }

    public static void deleteFile(String filePath) {
        try {
            Files.deleteIfExists(Paths.get(filePath));
        } catch (IOException e) {
            log.warn("文件删除失败: {}", e.getMessage());
        }
    }
}
