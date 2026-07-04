MT_Cavity : StateSaver {
	var <synth,
	cb,
	<group,
	<view,
	<cavityManager,
	<module,
	dragModule,
	running = true,
	bypassed = false,
	active,
	layerButtons,
	busFromModule,
	<cavityIndex;

	*initClass {
		StartUp.defer{
			SynthDef(\MT_CavityBypass,{
				arg cavityIndex, layer, busFromInputFunnel, outbus, busFromModule, pauseGate = 1, cb;
				var dry, wet, sig, amp, bypass, mix;

				# amp, bypass, mix = In.kr(cb,3);

				wet = In.ar(busFromModule,ModuleTensor.numChannelsPerBus);
				dry = In.ar(busFromInputFunnel,ModuleTensor.numChannelsPerBus);
				sig = XFade2.ar(dry,wet,mix.lag(0.03).linlin(0,1,-1,1));
				sig = SelectX.ar(bypass.lag(0.03),[sig,dry]);
				sig = sig * amp.dbamp.lag(0.03) * EnvGen.kr(Env.asr(0.03,1,0.03,\lin),pauseGate,doneAction:1);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	*new {
		arg target, layer, cavityIndex, cavityManager, id;
		^super.new.init(target,layer,cavityIndex,cavityManager, id);
	}

	init {
		arg target, layer, cavityIndex_, cavityManager_, id;
		var outbus = Bus.audio(target.server,ModuleTensor.numChannelsPerBus);

		cavityIndex = cavityIndex_;
		cavityManager = cavityManager_;
		parent = layer;
		identifier = id;
		parent.addSaveItem(identifier,this);

		cb = Bus.control(target.server,3);
		busFromModule = Bus.audio(target.server,ModuleTensor.numChannelsPerBus);
		group = Group(target,\addToTail);

		// IN BUS
		MT_InputBusAssign(target:group,addAction:\addBefore,parent:this,identifier:\inputBusAssign);

		synth = Synth.newPaused(\MT_CavityBypass,[
			\layer,layer.layer,
			\cavityIndex,cavityIndex,
			\busFromInputFunnel,saveItems[\inputBusAssign].outbus,
			\outbus,outbus,
			\cb,cb,
			\busFromModule,busFromModule,
		],group,\addAfter);

		this.makeLayout(layer.layer,cavityIndex,cb,outbus);
	}

	bypass {
		arg bool;
		bypassed = bool;
		this.updateSynthStates;
	}

	run {
		arg bool;
		running = bool;
		this.updateSynthStates;
	}

	active {
		arg bool;
		active = bool;
		this.updateSynthStates;
		fork({
			view.visible_(active);
			module !? _.visible_(active);
		},AppClock);
	}

	updateSynthStates {
		cb.setAt(1,bypassed.asInteger);

		if(module.notNil && active){
			module.run(bypassed.not && running && active);

			// if it is on and we're turning it off, do nothing because the doneAction will take care of it
			if(running && active){ synth.run(true) };
			synth.set(\pauseGate,(running && active).asInteger);

			// inputBusAssign
			saveItems[\inputBusAssign].run(running && active);
		}{
			// there is not a module:
			synth.set(\pauseGate,0);
			saveItems[\inputBusAssign].run(false);
		}
	}

	module_ {
		arg class, action;
		module !? (_.free);
		module = class.new(
			inBus: saveItems[\inputBusAssign].outbus,
			outBus: busFromModule,
			target: group,
			parent: this
		);
		this.updateSynthStates;
		this.addSaveItem(\module,module);
		dragModule.string_(module.class.name);
		action.(this);
	}

	clearModule {
		module !? (_.free);
		module = nil;
		this.updateSynthStates;
		dragModule.string_("");
		this.removeSaveItem(\module);
	}

	load {
		arg dict, mode;

		if((mode == StateSaver.systemLoad) && dict.includesKey(\module)){
			this.module_(dict[\module][\class]);
		};

		super.load(dict,mode);

	}

	makeLayout {
		arg layer_i, cavityIndex, cb, outbus;
		var busId = "/mt/layer%_index%".format(layer_i,cavityIndex).asSymbol;
		var inputBusAssign, module;

		MT_InputBusAssign.registerBus(
			bus:outbus,
			identifier:busId,
			nameString:"%: %".format(ModuleTensor.layerNames[layer_i],cavityIndex)
		);

		view = CompositeView();
		view.background = ModuleTensor.colors[\layers][layer_i].copy.alpha_((cavityIndex%3).linlin(0,2,0.2,1));

		view.layout = VLayout(
			this.createRecallButtons,
			this.row0(layer_i,cavityIndex,cb,busId),
			this.row1(layer_i,cavityIndex,cb,busId),
			this.row2(layer_i,cavityIndex,cb,busId),
			this.row3(layer_i,cavityIndex,cb,busId),
			this.row4(layer_i,cavityIndex,cb,busId),
			this.row5(layer_i,cavityIndex,cb,busId)
		);

		view.layout.spacing = 0;
		view.layout.margins = 1;
	}

	row0 {
		arg layer_i,cavityIndex,cb,busId,background;

		MT_Toggle(
			parent: this,
			identifier: \bypass,
			states:[
				["+",Color.black,Color.green],
				[">",Color.black,Color.yellow]
			],
			action:{
				arg b;
				this.bypass(b.value.asBoolean);
			},
			synthParamTarget:SynthParamTarget(cb.subBus(1),synth),
			initState:0,
			initAction:true
		);

		^HLayout(

			DragSource()
			.object_(this)
			.dragLabel_("Cavity"+cavityIndex)
			.string_(cavityIndex)
			.align_(\center)
			.background_(Color.gray(0.2))
			.stringColor_(Color.white)
			.minHeight_(16),

			StaticText().string_("Bp:").align_(\center).minHeight_(16),

			saveItems[\bypass].maxWidth_(16).minHeight_(16),

			saveItems[\bypass].createAssignmentButton.maxWidth_(16).minHeight_(16)
		).spacing_(0).margins_(0);
	}

	row1 {
		arg layer_i,cavityIndex,cb,busId,background;
		^saveItems[\inputBusAssign]
	}

	row2 {
		arg layer_i,cavityIndex,cb,busId,background;

		MT_Slider(
			parent: this,
			label:'Mx',
			controlSpec:ControlSpec(0,1,step:0.01),
			action: nil,
			initVal:1,
			initAction:true,
			layout:'horz',
			synthParamTarget:SynthParamTarget(cb.subBus(2),synth)
		);

		saveItems[\Mx].sliderView.minWidth_(0);

		^HLayout(
			saveItems[\Mx].minHeight_(16),
			saveItems[\Mx].createAssignmentButton.minWidth_(16).minHeight_(16)
		).spacing_(0).margins_(0)
	}

	row3 {
		arg layer_i,cavityIndex,cb,busId,background;

		MT_NumberBox(
			parent: this,
			identifier:\vol,
			controlSpec:ModuleTensor.volumeControlSpec,
			action: nil,
			initVal:0,
			initAction:true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		saveItems[\vol].gui.fixedWidth_(40);

		^HLayout(

			saveItems[\vol].minHeight_(16),

			dragModule = DragSink()
			.action_({arg ds;
				this.module_(ds.object);
			})
			.canReceiveDragHandler_({View.currentDrag.class.superclass == Meta_MT_Module})
			.mouseDownAction_({
				arg ds, x, y, modifiers, buttonNumber, clickCount;
				if(modifiers == 131072){ // shift was held
					module !? ({arg m; m.win !? (_.front);});
				};
			})
			.minHeight_(16),

			Button()
			.states_([["",Color.black,ModuleTensor.colors[\orange]]])
			.action_({
				this.clearModule;
			})
			.minWidth_(14)
			.minHeight_(16)

		).spacing_(0).margins_(0)
	}

	row4 {
		arg layer_i,cavityIndex,cb,busId,background;

		MT_Toggle(
			parent: this,
			identifier: \stop,
			states:[
				["X",Color.black,Color.red],
				["+",Color.black,Color.green]
			],action:{
				arg b;
				this.run(b.value.asBoolean);
			},
			initState:1,
			initAction:true,
			synthParamTarget:SynthParamTarget()
		);

		^HLayout(

			saveItems[\vol].createAssignmentButton.fixedWidth_(40).minHeight_(16),

			DragSource()
			.align_(\center)
			.font_(Font("Helvetica",12))
			.object_(busId)
			.dragLabel_("outbus of layer % cavity %".format(layer_i,cavityIndex))
			.string_("out")
			.minHeight_(16),

			StaticText().string_("St:").align_(\center).minHeight_(16),

			saveItems[\stop].maxWidth_(16).minHeight_(16),

			saveItems[\stop].createAssignmentButton.maxWidth_(16).minHeight_(16)
		).spacing_(0).margins_(0)
	}

	row5 {
		arg layer_i,cavityIndex,cb,busId,background;
		var lay = HLayout();

		layerButtons = Array.newClear(ModuleTensor.numLayers);

		// layer buttons
		ModuleTensor.numLayers.do({
			arg i;
			var but = Button();

			if(layer_i == i){

				but.states_([
					["",Color.black,ModuleTensor.colors[\layers][i]]
				]);

			}{

				but.states_([
					["",Color.black,Color.gray(0.8)],
					["",Color.black,ModuleTensor.colors[\layers][i]]
				]).action_({
					arg b;
					if(b.value.asBoolean){
						cavityManager.borrowCavity(cavityIndex,layer_i,i);
					}{
						cavityManager.restoreCavity(cavityIndex,i);
					};
				});

			};

			layerButtons[i] = but;

			lay.add(but.minHeight_(16));
		});

		^lay.spacing_(0).margins_(0);
	}

	setLayerButton {
		arg layer, state;
		layerButtons[layer].value_(state.asInteger);
	}
}