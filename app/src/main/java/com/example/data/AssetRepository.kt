package com.example.data

import kotlinx.coroutines.flow.Flow

class AssetRepository(private val assetDao: AssetDao) {
    val allAssets: Flow<List<Asset>> = assetDao.getAllAssets()
    val allServiceRecords: Flow<List<ServiceRecord>> = assetDao.getAllServiceRecords()

    fun getAssetById(id: Int): Flow<Asset?> = assetDao.getAssetById(id)

    fun getServiceRecordsForAsset(assetId: Int): Flow<List<ServiceRecord>> = 
        assetDao.getServiceRecordsForAsset(assetId)

    suspend fun insertAsset(asset: Asset): Long = assetDao.insertAsset(asset)

    suspend fun updateAsset(asset: Asset) = assetDao.updateAsset(asset)

    suspend fun deleteAssetById(id: Int) = assetDao.deleteAssetById(id)

    suspend fun insertServiceRecord(record: ServiceRecord): Long = assetDao.insertServiceRecord(record)

    suspend fun deleteServiceRecordById(id: Int) = assetDao.deleteServiceRecordById(id)
}
