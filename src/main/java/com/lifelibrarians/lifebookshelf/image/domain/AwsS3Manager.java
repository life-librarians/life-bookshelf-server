package com.lifelibrarians.lifebookshelf.image.domain;

import com.lifelibrarians.lifebookshelf.exception.ServiceException;
import com.lifelibrarians.lifebookshelf.log.LogLevel;
import com.lifelibrarians.lifebookshelf.log.Logging;
import com.lifelibrarians.lifebookshelf.utils.exception.UtilsExceptionStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.net.URL;
import java.time.Duration;
import java.time.Instant;

@Component
@Logging(level = LogLevel.DEBUG)
public class AwsS3Manager implements ObjectResourceManager {

    private final String bucket;
    private final S3Client s3Client;
    private final Long preSignedUrlExpiration;

    public AwsS3Manager(
            S3Client s3Client,
            @Value("${spring.cloud.aws.s3.bucket}") String bucket,
            @Value("${spring.cloud.aws.s3.expiration}") Long preSignedUrlExpiration) {
        this.s3Client = s3Client;
        this.bucket = bucket;
        this.preSignedUrlExpiration = preSignedUrlExpiration;
    }

    @Override
    public void upload(MultipartFile multipartFile, String objectKey) {
        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .contentType(multipartFile.getContentType())
                    .contentLength(multipartFile.getSize())
                    .build();

            s3Client.putObject(putObjectRequest, 
                    RequestBody.fromInputStream(multipartFile.getInputStream(), multipartFile.getSize()));
        } catch (Exception e) {
            throw new ServiceException(UtilsExceptionStatus.STORAGE_UPLOAD_ERROR);
        }
    }

    @Override
    public void delete(String key) {
        try {
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            s3Client.deleteObject(deleteObjectRequest);
        } catch (Exception e) {
            throw new ServiceException(UtilsExceptionStatus.STORAGE_DELETE_ERROR);
        }
    }

    @Override
    public String getObjectUrl(String key) {
        if (!doesObjectExist(key)) {
            return null;
        }
        return String.format("https://%s.s3.amazonaws.com/%s", bucket, key);
    }

    @Override
    public String getPreSignedUrl(String objectKey) {
        try {
            // LocalStack의 경우 간단한 URL 생성
            String endpoint = System.getProperty("spring.cloud.aws.s3.endpoint", "");
            if (endpoint.contains("localhost")) {
                return String.format("%s/%s/%s", endpoint, bucket, objectKey);
            }
            
            // 실제 AWS S3의 경우 presigned URL 생성 (간단한 구현)
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            
            // 임시로 일반 URL 반환 (실제 운영에서는 presigned URL 라이브러리 사용 필요)
            return String.format("https://%s.s3.amazonaws.com/%s", bucket, objectKey);
        } catch (Exception e) {
            throw new ServiceException(UtilsExceptionStatus.STORAGE_UPLOAD_ERROR);
        }
    }

    @Override
    public boolean doesObjectExist(String objectKey) {
        try {
            HeadObjectRequest headObjectRequest = HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            s3Client.headObject(headObjectRequest);
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
