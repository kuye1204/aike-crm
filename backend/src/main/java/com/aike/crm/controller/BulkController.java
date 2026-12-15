package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.entity.Project;
import com.aike.crm.service.CustomerService;
import com.aike.crm.service.ProjectService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;

/** Shared validation for manual entry and Excel import. Never updates existing records. */
@RestController @RequestMapping("/api/bulk") @RequiredArgsConstructor
public class BulkController {
    private final CustomerService customers;
    private final ProjectService projects;
    private final ObjectMapper json;
    public record Batch(List<Map<String,String>> rows) {}
    public record Checked(int rowNumber, Map<String,Object> data, List<String> errors) {}
    public record Preview(List<Checked> rows, int validCount, int errorCount) {}
    private static final Map<String,Integer> CUSTOMER_FIELDS = Map.of("customerName",100,"contactName",50,"phone",20,"wechat",50,"source",50,"level",10,"status",20,"remark",500);
    private static final Map<String,Integer> PROJECT_FIELDS = Map.ofEntries(Map.entry("customerName",100),Map.entry("projectName",200),Map.entry("projectType",50),Map.entry("source",50),Map.entry("status",20),Map.entry("description",1000),Map.entry("remark",500),Map.entry("projectImage",500),Map.entry("nasPath",500));
    private static final List<String> SOURCES = List.of("淘宝","线下介绍","海外独立站","朋友介绍","其他");

    @PostMapping("/{kind}/preview")
    public ApiResponse<Preview> preview(@PathVariable String kind,@RequestBody Batch batch) {
        return ApiResponse.success(check(kind,batch));
    }

    @PostMapping("/{kind}/commit")
    @Transactional(isolation=Isolation.SERIALIZABLE,rollbackFor=Exception.class)
    public ApiResponse<Map<String,Integer>> commit(@PathVariable String kind,@RequestBody Batch batch) {
        Preview result=check(kind,batch);
        if(result.errorCount()>0) throw new BusinessException("未保存任何数据，请重新校验：第"+result.rows().stream().filter(r->!r.errors().isEmpty()).findFirst().orElseThrow().rowNumber()+"行存在错误");
        for(Checked row:result.rows()) {
            Map<String,Object> data=new LinkedHashMap<>(row.data());
            boolean saved;
            if(kind.equals("customers")) saved=customers.save(json.convertValue(data,Customer.class));
            else { data.remove("customerName"); saved=projects.save(json.convertValue(data,Project.class)); }
            if(!saved) throw new BusinessException("保存失败，整批已撤销");
        }
        return ApiResponse.success(Map.of("created",result.validCount()));
    }

    private Preview check(String kind,Batch batch) {
        boolean customer=kind.equals("customers");
        if(!customer&&!kind.equals("projects")) throw new BusinessException("不支持的数据类型");
        if(batch==null||batch.rows()==null||batch.rows().isEmpty()||batch.rows().size()>500) throw new BusinessException("每批请填写 1 至 500 行");
        List<Checked> checked=new ArrayList<>(); Set<String> seen=new HashSet<>();
        for(int i=0;i<batch.rows().size();i++) {
            Map<String,String> raw=batch.rows().get(i);
            if(raw==null) throw new BusinessException("数据行不能为空");
            List<String> errors=new ArrayList<>(); Map<String,Object> data=new LinkedHashMap<>();
            int rowNumber=i+2;
            try { if(raw.containsKey("_row")) rowNumber=Integer.parseInt(raw.get("_row")); } catch(Exception ignored) {}
            for(var field:(customer?CUSTOMER_FIELDS:PROJECT_FIELDS).entrySet()) {
                String value=Objects.toString(raw.get(field.getKey()),"").trim();
                if(value.length()>field.getValue()) errors.add(field.getKey()+" 超过 "+field.getValue()+" 字");
                data.put(field.getKey(),value);
            }
            required(data,"customerName","客户名称",errors);
            choice(data,"source","来源",SOURCES,errors);
            if(customer) {
                choice(data,"level","等级",List.of("A","B","C"),errors);
                fallback(data,"status","跟进中");
                choice(data,"status","状态",List.of("跟进中","已成交","已付款","暂停","无效"),errors);
                String name=(String)data.get("customerName");
                if(!seen.add(name.toLowerCase(Locale.ROOT))) errors.add("本批客户名称重复");
                if(!name.isEmpty()&&customers.count(new LambdaQueryWrapper<Customer>().eq(Customer::getCustomerName,name))>0) errors.add("客户名称已存在，请使用编辑功能或区分名称");
            } else {
                required(data,"projectName","项目名称",errors);
                if("逆向抄数".equals(data.get("projectType"))) data.put("projectType","逆向");
                choice(data,"projectType","项目类型",List.of("逆向","结构设计","外观设计","模具","3D打印","文件转换","其他"),errors);
                fallback(data,"status","待报价");
                choice(data,"status","状态",List.of("待报价","进行中","已完成","暂停","已取消"),errors);
                for(String key:List.of("price","paidAmount")) {
                    String value=Objects.toString(raw.get(key),"").trim();
                    if(value.isEmpty()) value="0";
                    if(!value.matches("\\d{1,10}(\\.\\d{1,2})?")) errors.add((key.equals("price")?"报价金额":"已收金额")+"须为非负数字，最多两位小数、十位整数");
                    else data.put(key,new BigDecimal(value));
                }
                String name=(String)data.get("customerName"),projectName=(String)data.get("projectName");
                List<Customer> matches=name.isEmpty()?List.of():customers.list(new LambdaQueryWrapper<Customer>().eq(Customer::getCustomerName,name));
                if(matches.size()!=1) errors.add(matches.isEmpty()?"未找到客户，请先新增客户":"客户名称重名，请先区分客户名称");
                else {
                    Long id=matches.get(0).getId(); data.put("customerId",id);
                    if(!seen.add(id+"\u0000"+projectName.toLowerCase(Locale.ROOT))) errors.add("本批同一客户的项目名称重复");
                    if(projects.count(new LambdaQueryWrapper<Project>().eq(Project::getCustomerId,id).eq(Project::getProjectName,projectName))>0) errors.add("该客户已有同名项目");
                }
            }
            checked.add(new Checked(rowNumber,data,errors));
        }
        int invalid=(int)checked.stream().filter(r->!r.errors().isEmpty()).count();
        return new Preview(checked,checked.size()-invalid,invalid);
    }
    private void required(Map<String,Object> data,String key,String label,List<String> errors) { if("".equals(data.get(key))) errors.add(label+"必填"); }
    private void fallback(Map<String,Object> data,String key,String value) { if("".equals(data.get(key))) data.put(key,value); }
    private void choice(Map<String,Object> data,String key,String label,List<String> options,List<String> errors) { if(!"".equals(data.get(key))&&!options.contains(data.get(key))) errors.add(label+"请填写："+String.join("、",options)); }
}
