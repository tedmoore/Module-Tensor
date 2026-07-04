Y_Param {
	var y_buf, <guiAddress, index, height = 40, synth, oscFunc, parent, target, cmdName, bus, proxyGui;

	y_buf_ {
		arg y_buf_;
		y_buf = y_buf_;
		synth !? (_.set(\yBuf,y_buf));
	}

	*new {
		arg guiAddress, index, unique_id, target, parent;
		^super.new.init(guiAddress, index, unique_id, target, parent);
	}

	init {
		arg guiAddress_, index_, unique_id_, target_, parent_;

		cmdName = "/nn_mapper/%/y%/update".format(unique_id_,index_);

		guiAddress = guiAddress_;
		index = index_;
		parent = parent_;
		target = target_;

		if(HIDManager.guis[guiAddress].synthParamTarget.bus.notNil,{
			bus = HIDManager.guis[guiAddress].synthParamTarget.bus;
		},{
			bus = Bus.control(target_.server);
		});

		OSCFunc({
			arg msg;

			defer{
				if(HIDManager.guis[guiAddress].synthParamTarget.bus.notNil){
					defer{ HIDManager.guis[guiAddress].value_(this.processValue(msg[3])) };
				}{
					HIDManager.guis[guiAddress].valueAction_(this.processValue(msg[3]),StateSaver.active);
				};

				proxyGui.value_(msg[3]);
			};

		},cmdName);
	}
}

Y_Handle : Y_Param {

	// this is basically a dummy function to allow polymorphism with Y_Toggle
	processValue {
		arg val;
		^val;
	}

	getGuiProxy {
		proxyGui = MT_Slider(
			parent: parent,
			label: "y%".format(index).asSymbol,
			controlSpec: nil.asSpec,
			action: {
				arg sl;
				parent.y_buf.set(index,sl.value);
				HIDManager.guis[guiAddress].valueActionNormalized_(sl.value,StateSaver.active);
			},
			initVal: 0,
			initAction: false,
		);

		^proxyGui;
	}

	predicting_ {
		arg bool;

		if(synth.isNil && bool,{
			synth = {
				arg yBuf, bufIndex, outBus;
				var sig = BufRd.kr(1,yBuf,bufIndex,0,1);
				// sig.poll(label:"right out of buffer");
				sig = HIDManager.guis[guiAddress].controlSpec.map(sig);
				// sig.poll(label:"scaled");
				Out.kr(outBus,sig);
				SendReply.kr(Impulse.kr(30),cmdName,sig);
				nil;
			}.play(target,addAction:\addAfter,args:[
				\outBus,bus,
				\bufIndex,index,
				\yBuf,parent.y_buf
			]);
		},{
			synth !? (_.run(bool));
		});
	}

	randomize {
		var val = gauss(0,0.2);
		if(val < 0,{val = val + 1});

		proxyGui.matched = true;
		proxyGui.valueActionNormalized_(val.clip(0,1),StateSaver.active);
	}
}

Y_Toggle : Y_Param {

	processValue {
		arg val;
		^val.round;
	}

	getGuiProxy {
		proxyGui = MT_Toggle(
			parent: parent,
			identifier: "y%".format(index).asSymbol,
			states: [[0,Color.black,Color.white],[1,Color.black,Color.gray]],
			action: {
				arg but;
				parent.y_buf.set(index,but.value);
				HIDManager.guis[guiAddress].valueAction_(but.value,StateSaver.active);
			}
		);

		^HLayout(StaticText().string_("y%".format(index)),proxyGui);
	}

	predicting_ {
		arg bool;
		if(synth.isNil && bool,{
			synth = {
				arg yBuf, bufIndex, outBus;
				var sig = BufRd.kr(1,yBuf,bufIndex,0,1) > 0.5;
				// outBus.poll(label:"% outBus".format(thisMethod));
				Out.kr(outBus,sig);
				SendReply.kr(Impulse.kr(30),cmdName,sig);
				nil;
			}.play(target,addAction:\addAfter,args:[
				\outBus,bus,
				\bufIndex,index,
				\yBuf,parent.y_buf
			]);
		},{
			synth.run(bool);
		});
	}

	randomize {
		proxyGui.valueAction_([0,1].choose,StateSaver.active);
	}
}

NN_Mapper : StateSaver {
	const <activationFunctions = #["identity","sigmoid","relu","tanh"];
	classvar guiType2YParam;

	var
	nn,
	x_buf,
	x_bus,
	<y_buf,
	yds,
	xds,
	point_counter = 0,
	predictionGroup,
	x_params_scroll,
	continuousTrain = false,
	y_params_scroll,
	unique_id,
	server,
	y_params,
	synth,
	x_sliders,
	nn_path,
	trainingHasOccurred = false,
	parent,
	<color,
	<n_x_params;

	name {
		^saveItems[\name].value;
	}

	*initClass {
		guiType2YParam = IdentityDictionary.new;

		guiType2YParam[MT_Slider] = Y_Handle;
		guiType2YParam[MT_NumberBox] = Y_Handle;
		guiType2YParam[MT_Toggle] = MT_Toggle;
	}

	*new {
		arg parent;
		^super.new.init(parent);
	}

	init {
		arg parent_;

		color = Color(rrand(0.5,1.0),rrand(0.5,1.0),rrand(0.5,1.0));
		parent = parent_;
		y_params = List.new;

		unique_id = "%_%".format(Date.localtime.stamp,UniqueID.next).asSymbol;
		identifier = this.createIdentifierFromUniqueID(unique_id);

		this.makeGUI;
		this.organize_server(parent_.moduleTensor.server);
		this.create_x_sliders(2);

		^this;
	}

	createIdentifierFromUniqueID {
		arg uid;
		^"nnMapper_%".format(uid).asSymbol;
	}

	organize_server {
		arg ser,action;
		server = ser;
		this.updateYBuf(1); // a buffer needs to exist so we'll make it one sample long for starters
		predictionGroup = Group(server);
		xds = FluidDataSet(server);
		yds = FluidDataSet(server);
		nn = FluidMLPRegressor(server,[3,3],FluidMLPRegressor.sigmoid,FluidMLPRegressor.sigmoid,learnRate:0.1,batchSize:1,validation:0);
	}

	create_x_sliders {
		arg n_sliders;
		var ypos = 0;

		n_x_params = n_sliders;

		// free the synth so it's not doing anything
		synth !? (_.free);

		// recreate the bus with the appropriate number of values
		x_bus !? (_.free);
		x_bus = Bus.control(server,n_x_params);

		// recreate the buffer with the appropriate number of values
		x_buf !? (_.free);
		x_buf = Buffer.alloc(server,n_x_params);

		// reset the neural network and datasets
		nn.clear;
		xds.clear;
		yds.clear;

		// sync up after all that business
		server.sync;

		synth = {
			arg predicting = 0, ybuf;
			var x_in = In.kr(x_bus,n_x_params);
			var trig = Changed.kr(x_in.sum) * predicting;
			SendReply.kr(trig,"/triggeringPrediction",x_in);
			FluidKrToBuf.kr(x_in,x_buf);
			nn.kr(trig,x_buf,ybuf);
			nil;
		}.play(predictionGroup,args:[\ybuf,y_buf]);

		server.sync;

		x_sliders = n_x_params.collect{
			arg i;
			var w = x_params_scroll.bounds.width-26;
			var sl = MT_Slider(
				parent: this,
				label: "x-%".format(i).asSymbol,
				controlSpec: nil.asSpec,
				action: nil,
				initVal: 0,
				initAction: true,
				synthParamTarget: SynthParamTarget(x_bus.subBus(i),synth)
			);

			ypos = ypos + 20;

			sl;
		};

		x_params_scroll.canvas = View().layout_(VLayout(*x_sliders.collect{arg sl; HLayout(sl,sl.createAssignmentButton.maxWidth_(20))}));
	}

	updateYBuf {
		arg size;
		y_buf !? _.free;
		y_buf = Buffer.alloc(server,size);
		y_params.do{arg p; p.y_buf_(y_buf)};
		synth !? _.set(\ybuf,y_buf);
	}

	add_point {
		var id = "point-%".format(point_counter);

		xds.addPoint(id,x_buf);
		yds.addPoint(id,y_buf);

		point_counter = point_counter + 1;
	}

	train {
		nn.fit(xds,yds,{
			arg loss;
			trainingHasOccurred = true;
			nn_path = "%/saves/%.json".format(File.realpath(NN_Mapper.class.filenameSymbol).dirname,Date.localtime.stamp);
			loss.postln;
			if(continuousTrain,{
				this.train;
			});
		});
	}

	predicting_ {
		arg bool;
		synth.set(\predicting,bool.asInteger);
		y_params.do{arg p; p.predicting_(bool)};
	}

	makeGUI {
		var scroll_view_height = 160;

		win = Window("NN_Mapper",bounds:Rect(100,100,260,780));
		win.userCanClose_(false);

		win.layout = VLayout(

			HLayout(
				StaticText().string_("Name:"),
				MT_TextField(
					parent: this,
					identifier: \name,
					action: {
						arg tf;
						parent !? (_.reflow);
					}
				)
			),

			MT_NumberBox(
				parent: this,
				label: \numXParams,
				controlSpec: ControlSpec(2,8,step:1),
				action: {
					arg nb;
					fork({ this.create_x_sliders(nb.value.asInteger) },AppClock);
				},
				initVal: 2,
				initAction: false
			),

			StaticText().string_("INPUTS (X):"),

			x_params_scroll = ScrollView().fixedHeight_(scroll_view_height),

			HLayout(

				MT_Button(
					parent: this,
					identifier: \addPoint,
					state: ["Add Point"],
					action: {
						this.add_point;
					}
				),

				MT_Button(
					parent: this,
					identifier: \randomizeY,
					state: ["Randomize Y"],
					action: {
						this.randomizeY;
					}
				)
			),

			// MLP Parameters
			HLayout(
				StaticText().string_("hidden layers"),
				TextField()
				.string_("3 3")
				.action_{
					arg tf;
					var hl = tf.string.split($ ).collect{arg v; v.asInteger};
					nn.hiddenLayers_(hl);
				}
			),

			HLayout(
				StaticText().string_("activation"),
				MT_PopUpMenu(
					parent: this,
					identifier: \activation,
					items: NN_Mapper.activationFunctions,
					action: {
						arg pum;
						nn.activation_(pum.value);
					}
				)
				.value_(1)
			),

			HLayout(
				StaticText().string_("output activation"),
				MT_PopUpMenu(
					parent: this,
					identifier: \outputActivation,
					items: NN_Mapper.activationFunctions,
					action: {
						arg pum;
						nn.outputActivation_(pum.value);
					}
				)
				.value_(1);
			),

			MT_NumberBox(
				parent: this,
				label: \maxIter,
				controlSpec: ControlSpec(1,10000,step:1),
				action: {
					arg nb;
					nn.maxIter_(nb.value.asInteger);
				},
				initVal: 1000,
				initAction: false
			),

			MT_NumberBox(
				parent: this,
				label: \learnRate,
				controlSpec: ControlSpec(0.001,1.0),
				action: {
					arg nb;
					nn.learnRate_(nb.value);
				},
				initVal: 0.1,
				initAction: false,
			),

			MT_NumberBox(
				parent: this,
				label: \momentum,
				controlSpec: nil.asSpec,
				action: {
					arg nb;
					nn.momentum_(nb.value);
				},
				initVal: 0.9,
				initAction: false
			),

			MT_NumberBox(
				parent: this,
				label: \batchSize,
				controlSpec: ControlSpec(1,1000,step:1),
				action: {
					arg nb;
					nn.batchSize_(nb.value.asInteger);
				},
				initVal: 1,
				initAction: false
			),

			HLayout(
				MT_Button(
					parent: this,
					identifier: \train,
					state: ["Train"],
					action: {
						this.train;
					}
				),

				MT_Toggle(
					parent: this,
					identifier: \continuousTrain,
					states: [["Continuous Off"],["Continuous On"]],
					action: {
						arg but;
						continuousTrain = but.value.asBoolean;
						this.train;
					}
				)
			),

			MT_Toggle(
				parent: this,
				identifier: \predicting,
				states: [["Not Predicting"],["Predicting",Color.black,Color.green]],
				action: {
					arg but;
					this.predicting_(but.value.asBoolean);
				}
			),

			HLayout(
				StaticText().string_("Drop Y Params Here:"),
				MT_DragSink(
					parent: this,
					identifier: \yParamsSink,
					action: {
						arg ds;
						this.y_param_drop(ds.object);
						ds.string_("");
					}
				)
			),

			y_params_scroll = ScrollView().fixedHeight_(scroll_view_height),

			MT_Button(
				parent: this,
				identifier: \reset,
				state: ["Reset"],
				action: {
					xds.clear;
					yds.clear;
					nn.clear;
				}
			)
		);

		win.front;
	}

	y_param_drop {
		arg object;

		if(object.isKindOf(MT_Cavity),{

			object.module !? ({
				arg mod;

				TypeAssert(mod,MT_Module,thisMethod,true);

				if(mod.saveItems.notNil){
					mod.saveItems.keysValuesDo{
						arg key, val;
						if(val.isStateLoadable){
							if(val.isKindOf(MT_Toggle).or(val.isKindOf(MT_Handle)),{
								this.add_y_param(val.address);
							});
						};
					}
				}
			});
		},{
			this.add_y_param(object);
		});

	}

	add_y_param {
		arg y_param_address;
		var gui = HIDManager.guis[y_param_address];

		Assert(MT_GUI.canAssociateWithControlBus(gui),"% gui cannot associate with control bus % %".format(thisMethod,gui,y_param_address));

		y_params.add(guiType2YParam[gui.class].new(y_param_address,y_params.size,unique_id,predictionGroup,this));

		this.updateYBuf(y_params.size);

		y_params_scroll.canvas = View().layout_(
			VLayout(*y_params.collect{arg y; y.getGuiProxy})
		);
	}

	randomizeX {
		x_sliders.do{
			arg sl;
			var val = gauss(0,0.2);
			if(val < 0,{val = val + 1});
			sl.valueAction_(val.clip(0,1));
		};
	}

	randomizeY {
		y_params.do{
			arg param;
			param.randomize;
		};
	}

	save {
		var dict = IdentityDictionary.new;

		dict[\y_params] = y_params.collect{arg param; param.guiAddress};
		dict[\name] = saveItems[\name].value;
		dict[\color] = color;
		dict[\unique_id] = unique_id;
		dict[\n_x_params] = n_x_params;
		dict[\predicting] = saveItems[\predicting].value;
		dict[\nn_path] = nn_path;

		if(trainingHasOccurred){ nn.write(nn_path) };

		^dict;
	}

	load {
		arg dict, action;

		saveItems[\name].valueAction_(dict[\name]);
		color = dict[\color];

		// once the unique id is set, we need to use it to create the identifier
		unique_id = dict[\unique_id];
		identifier = this.createIdentifierFromUniqueID(unique_id);

		// build x and y params
		dict[\y_params].do{arg p; this.add_y_param(p)};
		this.create_x_sliders(dict[\n_x_params]);

		if(dict[\nn_path].notNil){
			if(File.exists(dict[\nn_path])){
				nn.read(dict[\nn_path],{
					nn_path = dict[\nn_path];
				});
			}{
				"% loaded_nn_path from load dictionary does not exist: %".format(thisMethod,dict[\nn_path]).warn;
			};
		}{
			"% Trying to load, but no nn file path found in saved Dictionary. (dict[\\nn_path] == nil)".format(thisMethod).warn;
		};

		saveItems[\predicting].valueAction_(dict[\predicting] ? 0, StateSaver.systemLoad);
	}

	free {
		win.close;
		synth !? (_.free);
		predictionGroup.free;
		nn.free;
		x_buf.free;
		x_bus.free;
		y_buf.free;
		yds.free;
		xds.free;
	}
}
